cmake_minimum_required(VERSION 3.22.1)
project(meshwarp C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(CMAKE_POSITION_INDEPENDENT_CODE ON)
include(FetchContent)
set(BOX2D_BUILD_UNIT_TESTS OFF CACHE BOOL "" FORCE)
set(BOX2D_BUILD_TESTBED OFF CACHE BOOL "" FORCE)
FetchContent_Declare(box2d
    GIT_REPOSITORY https://github.com/erincatto/box2d.git
    GIT_TAG v2.4.2)
FetchContent_MakeAvailable(box2d)

FetchContent_Declare(oboe
    GIT_REPOSITORY https://github.com/google/oboe.git
    GIT_TAG 1.9.3)
FetchContent_MakeAvailable(oboe)

add_library(meshwarp SHARED meshwarp.cpp cape.cpp voicedsp.cpp drop.cpp warp.cpp recorder.cpp)
target_link_libraries(meshwarp PRIVATE box2d oboe)
# Halaman memori 16 KB (Android 15+)
target_link_options(meshwarp PRIVATE "-Wl,-z,max-page-size=16384")

# Auto-Subtitle (whisper.cpp). -O3 wajib: tanpa optimasi, build debug sangat lambat.
add_compile_options(-O3)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
FetchContent_Declare(whisper
    GIT_REPOSITORY https://github.com/ggml-org/whisper.cpp.git
    GIT_TAG v1.8.2)
FetchContent_MakeAvailable(whisper)

add_library(whisperjni SHARED whisperjni.cpp)
target_link_libraries(whisperjni PRIVATE whisper)
target_link_options(whisperjni PRIVATE "-Wl,-z,max-page-size=16384")

# Peredam bising AI (RNNoise, BSD). v0.1.1 sudah membawa bobot modelnya.
FetchContent_Declare(rnnoise
    GIT_REPOSITORY https://github.com/xiph/rnnoise.git
    GIT_TAG v0.1.1)
FetchContent_MakeAvailable(rnnoise)
set(RN ${rnnoise_SOURCE_DIR}/src)
target_sources(meshwarp PRIVATE aidenoise.cpp
    ${RN}/denoise.c ${RN}/rnn.c ${RN}/rnn_data.c ${RN}/rnn_reader.c
    ${RN}/pitch.c ${RN}/kiss_fft.c ${RN}/celt_lpc.c)
target_include_directories(meshwarp PRIVATE ${rnnoise_SOURCE_DIR}/include)

include(mypaint.cmake)
include(phones.cmake)
