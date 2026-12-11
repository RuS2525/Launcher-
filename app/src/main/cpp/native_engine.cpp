
#include <jni.h>
#include <string>
#include <cstdint>
#include <cstring>

#include <sys/mman.h>
#include <unistd.h>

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

extern "C"
JNIEXPORT jstring JNICALL
Java_dev_directexe_launcher_NativeEngine_nativeRunArm64Test(
    JNIEnv* env,
    jobject thiz
) {
    (void)thiz;

#if defined(__aarch64__)

    // MOV W0, #42
    // RET
    const uint32_t arm64Code[] = {
        0x52800540,
        0xD65F03C0
    };

    const long pageSize = sysconf(_SC_PAGESIZE);

    if (pageSize <= 0) {
        return env->NewStringUTF("Ошибка размера страницы памяти");
    }

    void* memory = mmap(
        nullptr,
        static_cast<size_t>(pageSize),
        PROT_READ | PROT_WRITE,
        MAP_PRIVATE | MAP_ANONYMOUS,
        -1,
        0
    );

    if (memory == MAP_FAILED) {
        return env->NewStringUTF("Ошибка выделения памяти");
    }

    std::memcpy(
        memory,
        arm64Code,
        sizeof(arm64Code)
    );

    __builtin___clear_cache(
        static_cast<char*>(memory),
        static_cast<char*>(memory) + sizeof(arm64Code)
    );

    if (mprotect(
        memory,
        static_cast<size_t>(pageSize),
        PROT_READ | PROT_EXEC
    ) != 0) {
        munmap(memory, static_cast<size_t>(pageSize));
        return env->NewStringUTF("Ошибка разрешения исполнения ARM64");
    }

    using Arm64Function = int (*)();

    auto function = reinterpret_cast<Arm64Function>(memory);

    const int result = function();

    munmap(memory, static_cast<size_t>(pageSize));

    const std::string message =
        "ARM64 execution successful. Result: " +
        std::to_string(result);

    return env->NewStringUTF(message.c_str());

#else

    return env->NewStringUTF(
        "ARM64 execution is not supported on this architecture"
    );

#endif
}
