#include <jni.h>
#include <llama.h>

#include <algorithm>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

namespace {
std::mutex g_model_mutex;
llama_model *g_model = nullptr;
llama_context *g_context = nullptr;
bool g_backend_initialized = false;
std::atomic<bool> g_cancel_generation{false};

std::string jstring_to_utf8(JNIEnv *env, jstring value) {
    if (value == nullptr) return {};
    const jchar *chars = env->GetStringChars(value, nullptr);
    if (chars == nullptr) return {};
    const jsize length = env->GetStringLength(value);
    std::string output;
    output.reserve(static_cast<size_t>(length) * 3);
    for (jsize i = 0; i < length; ++i) {
        uint32_t codepoint = chars[i];
        if (codepoint >= 0xD800 && codepoint <= 0xDBFF &&
            i + 1 < length && chars[i + 1] >= 0xDC00 && chars[i + 1] <= 0xDFFF) {
            codepoint = 0x10000 + ((codepoint - 0xD800) << 10) +
                    (static_cast<uint32_t>(chars[++i]) - 0xDC00);
        } else if (codepoint >= 0xD800 && codepoint <= 0xDFFF) {
            codepoint = 0xFFFD;
        }
        if (codepoint <= 0x7F) {
            output.push_back(static_cast<char>(codepoint));
        } else if (codepoint <= 0x7FF) {
            output.push_back(static_cast<char>(0xC0 | (codepoint >> 6)));
            output.push_back(static_cast<char>(0x80 | (codepoint & 0x3F)));
        } else if (codepoint <= 0xFFFF) {
            output.push_back(static_cast<char>(0xE0 | (codepoint >> 12)));
            output.push_back(static_cast<char>(0x80 | ((codepoint >> 6) & 0x3F)));
            output.push_back(static_cast<char>(0x80 | (codepoint & 0x3F)));
        } else {
            output.push_back(static_cast<char>(0xF0 | (codepoint >> 18)));
            output.push_back(static_cast<char>(0x80 | ((codepoint >> 12) & 0x3F)));
            output.push_back(static_cast<char>(0x80 | ((codepoint >> 6) & 0x3F)));
            output.push_back(static_cast<char>(0x80 | (codepoint & 0x3F)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return output;
}

void unload_model_locked() {
    g_cancel_generation.store(true);
    if (g_context != nullptr) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
}

bool process_tokens(llama_context *ctx, llama_batch_ext *batch,
                    const std::vector<llama_token> &tokens,
                    int32_t offset, int32_t count) {
    llama_batch_ext_clear(batch);
    for (int32_t i = 0; i < count; ++i) {
        const int32_t index = llama_batch_ext_add_token(batch, 0, tokens[offset + i]);
        if (index < 0) return false;
        const llama_pos position = offset + i;
        if (!llama_batch_ext_set_pos(batch, index, &position)) return false;
    }
    if (count <= 0) return false;
    if (!llama_batch_ext_set_output_logits(batch, count - 1, true)) return false;
    return llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0;
}

bool emit_token(JNIEnv *env, jobject callback, jmethodID on_token,
                const llama_vocab *vocab, llama_token token,
                std::string &pending_utf8) {
    std::vector<char> buffer(128);
    int32_t size = llama_token_to_piece(vocab, token, buffer.data(),
                                        static_cast<int32_t>(buffer.size()), 0, true);
    if (size < 0) {
        buffer.resize(static_cast<size_t>(-size));
        size = llama_token_to_piece(vocab, token, buffer.data(),
                                    static_cast<int32_t>(buffer.size()), 0, true);
    }
    if (size < 0) return false;
    pending_utf8.append(buffer.data(), static_cast<size_t>(size));

    // Token pieces may split a multi-byte UTF-8 character. Convert only complete
    // code points to UTF-16 before crossing JNI; NewStringUTF is not safe for
    // arbitrary token byte fragments or four-byte UTF-8 characters.
    std::u16string utf16;
    size_t consumed = 0;
    while (consumed < pending_utf8.size()) {
        const auto *bytes = reinterpret_cast<const unsigned char *>(pending_utf8.data());
        const unsigned char lead = bytes[consumed];
        uint32_t codepoint = 0;
        size_t width = 0;
        if (lead <= 0x7F) {
            codepoint = lead;
            width = 1;
        } else if ((lead & 0xE0) == 0xC0) {
            codepoint = lead & 0x1F;
            width = 2;
        } else if ((lead & 0xF0) == 0xE0) {
            codepoint = lead & 0x0F;
            width = 3;
        } else if ((lead & 0xF8) == 0xF0) {
            codepoint = lead & 0x07;
            width = 4;
        } else {
            codepoint = 0xFFFD;
            width = 1;
        }
        if (consumed + width > pending_utf8.size()) break;

        bool valid = true;
        for (size_t j = 1; j < width; ++j) {
            const unsigned char continuation = bytes[consumed + j];
            if ((continuation & 0xC0) != 0x80) {
                valid = false;
                break;
            }
            codepoint = (codepoint << 6) | (continuation & 0x3F);
        }
        if ((width == 2 && codepoint < 0x80) ||
            (width == 3 && codepoint < 0x800) ||
            (width == 4 && codepoint < 0x10000) ||
            codepoint > 0x10FFFF ||
            (codepoint >= 0xD800 && codepoint <= 0xDFFF)) {
            valid = false;
        }
        if (!valid) {
            codepoint = 0xFFFD;
            width = 1;
        }

        if (codepoint <= 0xFFFF) {
            utf16.push_back(static_cast<char16_t>(codepoint));
        } else {
            codepoint -= 0x10000;
            utf16.push_back(static_cast<char16_t>(0xD800 + (codepoint >> 10)));
            utf16.push_back(static_cast<char16_t>(0xDC00 + (codepoint & 0x3FF)));
        }
        consumed += width;
    }

    if (consumed > 0) pending_utf8.erase(0, consumed);
    if (utf16.empty()) return true;

    jstring piece = env->NewString(
            reinterpret_cast<const jchar *>(utf16.data()),
            static_cast<jsize>(utf16.size()));
    if (piece == nullptr) return false;
    const jboolean keep_going = env->CallBooleanMethod(callback, on_token, piece);
    env->DeleteLocalRef(piece);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return false;
    }
    return keep_going == JNI_TRUE;
}

bool flush_pending_utf8(JNIEnv *env, jobject callback, jmethodID on_token,
                        std::string &pending_utf8) {
    if (pending_utf8.empty()) return true;
    const jchar replacement = 0xFFFD;
    jstring piece = env->NewString(&replacement, 1);
    pending_utf8.clear();
    if (piece == nullptr) return false;
    const jboolean keep_going = env->CallBooleanMethod(callback, on_token, piece);
    env->DeleteLocalRef(piece);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return false;
    }
    return keep_going == JNI_TRUE;
}
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeRuntimeVersion(
        JNIEnv *env, jobject /* thiz */) {
    const char *version = llama_version();
    return env->NewStringUTF(version != nullptr ? version : "unknown");
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeLoadModel(
        JNIEnv *env, jobject /* thiz */, jstring model_path, jint context_size) {
    if (model_path == nullptr) return JNI_FALSE;

    const std::string path = jstring_to_utf8(env, model_path);
    if (path.empty()) return JNI_FALSE;

    const uint32_t safe_context = static_cast<uint32_t>(
            std::clamp(context_size, 512, 2048));

    std::lock_guard<std::mutex> lock(g_model_mutex);
    unload_model_locked();

    if (!g_backend_initialized) {
        llama_backend_init();
        g_backend_initialized = true;
    }

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path.c_str(), model_params);
    if (g_model == nullptr) return JNI_FALSE;

    llama_context_params context_params = llama_context_default_params();
    context_params.n_ctx = safe_context;
    context_params.n_batch = 128;
    context_params.n_ubatch = 128;
    const unsigned int available = std::thread::hardware_concurrency();
    const int threads = static_cast<int>(std::clamp(
            available > 1 ? available - 1 : 1u, 1u, 6u));
    context_params.n_threads = threads;
    context_params.n_threads_batch = threads;

    g_context = llama_init_from_model(g_model, context_params);
    if (g_context == nullptr) {
        unload_model_locked();
        return JNI_FALSE;
    }
    g_cancel_generation.store(false);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeGenerateConversation(
        JNIEnv *env, jobject /* thiz */, jobjectArray roles, jobjectArray contents,
        jint max_tokens, jobject callback) {
    if (roles == nullptr || contents == nullptr || callback == nullptr) return JNI_FALSE;
    const jsize message_count = env->GetArrayLength(roles);
    if (message_count <= 0 || message_count > 32 ||
        env->GetArrayLength(contents) != message_count) return JNI_FALSE;

    std::vector<std::string> role_texts;
    std::vector<std::string> content_texts;
    std::vector<llama_chat_message> chat_messages;
    role_texts.reserve(static_cast<size_t>(message_count));
    content_texts.reserve(static_cast<size_t>(message_count));
    chat_messages.reserve(static_cast<size_t>(message_count));
    for (jsize i = 0; i < message_count; ++i) {
        auto role = static_cast<jstring>(env->GetObjectArrayElement(roles, i));
        auto content = static_cast<jstring>(env->GetObjectArrayElement(contents, i));
        if (role == nullptr || content == nullptr) {
            if (role != nullptr) env->DeleteLocalRef(role);
            if (content != nullptr) env->DeleteLocalRef(content);
            return JNI_FALSE;
        }
        role_texts.push_back(jstring_to_utf8(env, role));
        content_texts.push_back(jstring_to_utf8(env, content));
        env->DeleteLocalRef(role);
        env->DeleteLocalRef(content);
        const std::string &r = role_texts.back();
        const std::string &c = content_texts.back();
        if ((r != "system" && r != "user" && r != "assistant") || c.empty()) return JNI_FALSE;
    }
    for (size_t i = 0; i < role_texts.size(); ++i) {
        chat_messages.push_back({role_texts[i].c_str(), content_texts[i].c_str()});
    }

    jclass callback_class = env->GetObjectClass(callback);
    if (callback_class == nullptr) return JNI_FALSE;
    const jmethodID on_token = env->GetMethodID(
            callback_class, "onToken", "(Ljava/lang/String;)Z");
    env->DeleteLocalRef(callback_class);
    if (on_token == nullptr) return JNI_FALSE;

    std::lock_guard<std::mutex> lock(g_model_mutex);
    if (g_model == nullptr || g_context == nullptr) return JNI_FALSE;
    g_cancel_generation.store(false);

    const llama_vocab *vocab = llama_model_get_vocab(g_model);
    if (vocab == nullptr) return JNI_FALSE;

    // Apply the model's native template to the complete role/content history.
    // This preserves system, user and assistant turns as distinct messages.
    std::string formatted_prompt;
    const char *chat_template = llama_model_chat_template(g_model, nullptr);
    if (chat_template != nullptr) {
        const int32_t required = llama_chat_apply_template(
                chat_template, chat_messages.data(),
                static_cast<int32_t>(chat_messages.size()), true, nullptr, 0);
        if (required > 0) {
            std::vector<char> formatted(static_cast<size_t>(required) + 1);
            const int32_t written = llama_chat_apply_template(
                    chat_template, chat_messages.data(),
                    static_cast<int32_t>(chat_messages.size()), true,
                    formatted.data(), static_cast<int32_t>(formatted.size()));
            if (written > 0 && written <= static_cast<int32_t>(formatted.size())) {
                formatted_prompt.assign(formatted.data(), static_cast<size_t>(written));
            }
        }
    }
    if (formatted_prompt.empty()) {
        for (const auto &message : chat_messages) {
            formatted_prompt += "<" + std::string(message.role) + ">\n";
            formatted_prompt += message.content;
            formatted_prompt += "\n";
        }
        formatted_prompt += "<assistant>\n";
    }

    const int32_t needed = llama_tokenize(vocab, formatted_prompt.c_str(),
            static_cast<int32_t>(formatted_prompt.size()), nullptr, 0, true, true);
    if (needed == INT32_MIN || needed >= 0) return JNI_FALSE;
    std::vector<llama_token> tokens(static_cast<size_t>(-needed));
    if (tokens.empty() || llama_tokenize(vocab, formatted_prompt.c_str(),
            static_cast<int32_t>(formatted_prompt.size()), tokens.data(),
            static_cast<int32_t>(tokens.size()), true, true) < 0) {
        return JNI_FALSE;
    }

    const int32_t context_limit = static_cast<int32_t>(llama_n_ctx(g_context));
    const int32_t generation_limit = std::clamp(max_tokens, 1, 256);
    if (tokens.size() >= static_cast<size_t>(context_limit)) return JNI_FALSE;
    const int32_t allowed_prompt = context_limit - generation_limit;
    if (static_cast<int32_t>(tokens.size()) > allowed_prompt) return JNI_FALSE;

    llama_memory_clear(llama_get_memory(g_context), true);
    llama_batch_ext *batch = llama_batch_ext_init(g_context);
    if (batch == nullptr) return JNI_FALSE;
    llama_sampler *sampler = llama_sampler_chain_init(
            llama_sampler_chain_default_params());
    if (sampler == nullptr) {
        llama_batch_ext_free(batch);
        return JNI_FALSE;
    }
    llama_sampler *greedy = llama_sampler_init_greedy();
    if (greedy == nullptr) {
        llama_sampler_free(sampler);
        llama_batch_ext_free(batch);
        return JNI_FALSE;
    }
    llama_sampler_chain_add(sampler, greedy);

    bool success = true;
    const int32_t batch_capacity = static_cast<int32_t>(llama_n_batch(g_context));
    int32_t offset = 0;
    while (offset < static_cast<int32_t>(tokens.size()) &&
           !g_cancel_generation.load()) {
        const int32_t count = std::min(batch_capacity,
                static_cast<int32_t>(tokens.size()) - offset);
        if (!process_tokens(g_context, batch, tokens, offset, count)) {
            success = false;
            break;
        }
        offset += count;
    }

    int32_t generated = 0;
    std::string pending_utf8;
    while (success && !g_cancel_generation.load() &&
           generated < generation_limit) {
        const llama_token next = llama_sampler_sample(sampler, g_context, -1);
        if (llama_vocab_is_eog(vocab, next)) break;
        if (!emit_token(env, callback, on_token, vocab, next, pending_utf8)) {
            if (!env->ExceptionCheck()) g_cancel_generation.store(true);
            break;
        }
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
            success = false;
            break;
        }
        ++generated;
        if (generated >= generation_limit) break;

        llama_batch_ext_clear(batch);
        const int32_t index = llama_batch_ext_add_token(batch, 0, next);
        const llama_pos position = static_cast<llama_pos>(tokens.size()) + generated - 1;
        if (index < 0 || !llama_batch_ext_set_pos(batch, index, &position) ||
            !llama_batch_ext_set_output_logits(batch, index, true) ||
            llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
            success = false;
            break;
        }
    }

    if (success && !g_cancel_generation.load()) {
        success = flush_pending_utf8(env, callback, on_token, pending_utf8);
    }
    llama_sampler_free(sampler);
    llama_batch_ext_free(batch);
    return success && !g_cancel_generation.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeCancelGeneration(
        JNIEnv * /* env */, jobject /* thiz */) {
    g_cancel_generation.store(true);
}

extern "C" JNIEXPORT void JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeUnloadModel(
        JNIEnv * /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_model_mutex);
    unload_model_locked();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeIsModelLoaded(
        JNIEnv * /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_model_mutex);
    return g_model != nullptr && g_context != nullptr ? JNI_TRUE : JNI_FALSE;
}
