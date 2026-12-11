#include <jni.h>
#include <string>
#include <cstdint>
#include <cstring>
#include <vector>
#include <limits>

#include <sys/mman.h>
#include <unistd.h>

extern "C" intptr_t directexe_translate_x64(
    const uint8_t* code,
    size_t code_len,
    uint32_t* output,
    size_t output_capacity
);

extern "C"
JNIEXPORT jstring JNICALL
Java_dev_directexe_launcher_NativeEngine_nativeGetEngineStatus(
    JNIEnv* env,
    jobject thiz
) {
    (void)thiz;
    const std::string status = "DirectEXE Native Engine initialized";
    return env->NewStringUTF(status.c_str());
}

extern "C"
JNIEXPORT jintArray JNICALL
Java_dev_directexe_launcher_NativeEngine_nativeTranslateX64(
    JNIEnv* env,
    jobject thiz,
    jbyteArray input
) {
    (void)thiz;

    if (input == nullptr) return nullptr;

    const jsize inputLength = env->GetArrayLength(input);
    if (inputLength <= 0 || inputLength > 1024 * 1024) return nullptr;

    std::vector<uint8_t> code(static_cast<size_t>(inputLength));
    env->GetByteArrayRegion(
        input, 0, inputLength,
        reinterpret_cast<jbyte*>(code.data())
    );
    if (env->ExceptionCheck()) return nullptr;

    const size_t capacity = static_cast<size_t>(inputLength) * 2 + 8;
    std::vector<uint32_t> translated(capacity);

    const intptr_t result = directexe_translate_x64(
        code.data(), code.size(), translated.data(), translated.size()
    );

    if (result <= 0 ||
        static_cast<size_t>(result) > translated.size() ||
        result > std::numeric_limits<jsize>::max()) {
        return nullptr;
    }

    std::vector<jint> javaInstructions(static_cast<size_t>(result));
    for (size_t i = 0; i < javaInstructions.size(); ++i) {
        javaInstructions[i] = static_cast<jint>(translated[i]);
    }

    jintArray output = env->NewIntArray(
        static_cast<jsize>(javaInstructions.size())
    );
    if (output == nullptr) return nullptr;

    env->SetIntArrayRegion(
        output, 0, static_cast<jsize>(javaInstructions.size()),
        javaInstructions.data()
    );
    return output;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_dev_directexe_launcher_NativeEngine_nativeTranslateAndRunX64(
    JNIEnv* env,
    jobject thiz,
    jbyteArray input
) {
    (void)thiz;

#if defined(__aarch64__)
    if (input == nullptr) {
        return env->NewStringUTF("Ошибка: входной код отсутствует");
    }

    const jsize inputLength = env->GetArrayLength(input);
    if (inputLength <= 0 || inputLength > 1024 * 1024) {
        return env->NewStringUTF("Ошибка: недопустимый размер кода");
    }

    std::vector<uint8_t> code(static_cast<size_t>(inputLength));
    env->GetByteArrayRegion(
        input, 0, inputLength,
        reinterpret_cast<jbyte*>(code.data())
    );
    if (env->ExceptionCheck()) return nullptr;

    const size_t capacity = static_cast<size_t>(inputLength) * 2 + 8;
    std::vector<uint32_t> translated(capacity);

    const intptr_t count = directexe_translate_x64(
        code.data(), code.size(), translated.data(), translated.size()
    );

    if (count <= 0 || static_cast<size_t>(count) > translated.size()) {
        return env->NewStringUTF(
            "Ошибка: JIT не смог перевести этот набор инструкций"
        );
    }

    // Разрешаем запуск только завершённого кода с ARM64 RET в конце.
    if (translated[static_cast<size_t>(count) - 1] != 0xD65F03C0) {
        return env->NewStringUTF(
            "Ошибка: программа не содержит завершающую инструкцию RET"
        );
    }

    const size_t codeSize = static_cast<size_t>(count) * sizeof(uint32_t);
    const long pageSize = sysconf(_SC_PAGESIZE);
    if (pageSize <= 0 || codeSize > static_cast<size_t>(pageSize)) {
        return env->NewStringUTF("Ошибка размера исполняемого кода");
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

    std::memcpy(memory, translated.data(), codeSize);
    __builtin___clear_cache(
        static_cast<char*>(memory),
        static_cast<char*>(memory) + codeSize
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
    const auto function = reinterpret_cast<Arm64Function>(memory);
    const int result = function();

    munmap(memory, static_cast<size_t>(pageSize));

    const std::string message =
        "JIT execution successful. Result: " + std::to_string(result);
    return env->NewStringUTF(message.c_str());
#else
    return env->NewStringUTF("Выполнение поддерживается только на ARM64");
#endif
}

extern "C"
JNIEXPORT jstring JNICALL
Java_dev_directexe_launcher_NativeEngine_nativeRunArm64Test(
    JNIEnv* env,
    jobject thiz
) {
    (void)thiz;

#if defined(__aarch64__)
    const uint32_t arm64Code[] = {
        0x52800540,
        0xD65F03C0
    };

    const long pageSize = sysconf(_SC_PAGESIZE);
    if (pageSize <= 0) {
        return env->NewStringUTF("Ошибка размера страницы памяти");
    }

    void* memory = mmap(
        nullptr, static_cast<size_t>(pageSize),
        PROT_READ | PROT_WRITE,
        MAP_PRIVATE | MAP_ANONYMOUS, -1, 0
    );

    if (memory == MAP_FAILED) {
        return env->NewStringUTF("Ошибка выделения памяти");
    }

    std::memcpy(memory, arm64Code, sizeof(arm64Code));
    __builtin___clear_cache(
        static_cast<char*>(memory),
        static_cast<char*>(memory) + sizeof(arm64Code)
    );

    if (mprotect(
        memory, static_cast<size_t>(pageSize),
        PROT_READ | PROT_EXEC
    ) != 0) {
        munmap(memory, static_cast<size_t>(pageSize));
        return env->NewStringUTF("Ошибка разрешения исполнения ARM64");
    }

    using Arm64Function = int (*)();
    const auto function = reinterpret_cast<Arm64Function>(memory);
    const int result = function();
    munmap(memory, static_cast<size_t>(pageSize));

    const std::string message =
        "ARM64 execution successful. Result: " + std::to_string(result);
    return env->NewStringUTF(message.c_str());
#else
    return env->NewStringUTF(
        "ARM64 execution is not supported on this architecture"
    );
#endif
}
