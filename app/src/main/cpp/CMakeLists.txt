cmake_minimum_required(VERSION 3.22.1)
project(odin_llama_android LANGUAGES C CXX)

include(FetchContent)

# Reproducible upstream dependency: llama.cpp tag b13792, resolved to an immutable commit.
FetchContent_Declare(
    llama_cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG 4ce0974e706b419540b3b3e94d08210963761654
    GIT_PROGRESS TRUE
)

# Keep the Android package lean and CPU-portable. Mali-G52 is not assumed to
# support the Adreno/OpenCL path; GPU offload remains disabled.
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_CPU_KLEIDIAI ON CACHE BOOL "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)

FetchContent_MakeAvailable(llama_cpp)

add_library(odin_llama SHARED native_llama_jni.cpp)
target_compile_features(odin_llama PRIVATE cxx_std_17)
target_include_directories(odin_llama PRIVATE
    ${llama_cpp_SOURCE_DIR}/include
)
target_link_libraries(odin_llama PRIVATE llama)
