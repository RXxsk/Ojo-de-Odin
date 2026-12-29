#include <jni.h>
#include <llama.h>

#include <algorithm>
#include <cstdint>
#include <mutex>
#include <string>
#include <thread>

namespace {
std::mutex g_model_mutex;
llama_model *g_model = nullptr;
llama_context *g_context = nullptr;
bool g_backend_initialized = false;

void unload_model_locked() {
    if (g_context != nullptr) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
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

    const char *path_chars = env->GetStringUTFChars(model_path, nullptr);
    if (path_chars == nullptr) return JNI_FALSE;
    const std::string path(path_chars);
    env->ReleaseStringUTFChars(model_path, path_chars);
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
    model_params.n_gpu_layers = 0; // CPU-only baseline for Mali-G52 devices.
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
    return JNI_TRUE;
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
