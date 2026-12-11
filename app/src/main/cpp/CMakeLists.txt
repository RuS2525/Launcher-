
cmake_minimum_required(VERSION 3.22.1)

project(DirectEXE)

if(NOT ANDROID_ABI STREQUAL "arm64-v8a")
    message(FATAL_ERROR
        "DirectEXE Rust JIT supports only arm64-v8a. Current ABI: ${ANDROID_ABI}"
    )
endif()

add_library(
    directexe
    SHARED
    native_engine.cpp
)

set(RUST_LIB
    "${CMAKE_CURRENT_SOURCE_DIR}/rust/arm64-v8a/libdirectexe_jit.a"
)

if(NOT EXISTS "${RUST_LIB}")
    message(FATAL_ERROR
        "Rust ARM64 library not found: ${RUST_LIB}"
    )
endif()

find_library(log-lib log)
find_library(android-lib android)

target_compile_features(
    directexe
    PRIVATE
    cxx_std_17
)

target_compile_options(
    directexe
    PRIVATE
    -Wall
    -Wextra
)

target_link_libraries(
    directexe
    PRIVATE
    ${RUST_LIB}
    ${log-lib}
    ${android-lib}
)
