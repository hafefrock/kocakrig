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
