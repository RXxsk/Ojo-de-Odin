#include <jni.h>
#include <llama.h>

extern "C" JNIEXPORT jstring JNICALL
Java_com_avambella_localai_bridge_NativeLlama_nativeRuntimeVersion(
        JNIEnv *env,
        jobject /* thiz */) {
    const char *version = llama_version();
    return env->NewStringUTF(version != nullptr ? version : "unknown");
}
