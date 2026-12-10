
cmake_minimum_required(VERSION 3.22.1)

project(DirectEXE)

add_library(
    directexe
    SHARED
    native_engine.cpp
)

find_library(
    log-lib
    log
)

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
    ${log-lib}
)
