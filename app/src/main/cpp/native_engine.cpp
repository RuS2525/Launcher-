
#include <jni.h>
#include <string>

extern "C"
JNIEXPORT jstring JNICALL
Java_dev_directexe_launcher_NativeEngine_nativeGetEngineStatus(
    JNIEnv* env,
    jobject thiz
) {
    (void)thiz;

    const std::string status =
        "DirectEXE Native Engine initialized";

    return env->NewStringUTF(status.c_str());
}
