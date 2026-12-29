cmake_minimum_required(VERSION 3.22.1)
project(meshwarp CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(meshwarp SHARED meshwarp.cpp)
# Halaman memori 16 KB (Android 15+)
target_link_options(meshwarp PRIVATE "-Wl,-z,max-page-size=16384")
