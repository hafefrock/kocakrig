# Pengenal fonem: PocketSphinx (BSD), mesin yang juga dipakai Rhubarb Lip Sync.
FetchContent_Declare(pocketsphinx
    GIT_REPOSITORY https://github.com/cmusphinx/pocketsphinx.git
    GIT_TAG v5.0.3
    SOURCE_SUBDIR tidak-ada)  # hanya unduh; ditambahkan manual di bawah
FetchContent_MakeAvailable(pocketsphinx)
set(PS_BIN ${CMAKE_CURRENT_BINARY_DIR}/pocketsphinx-lib)
if(NOT TARGET check)
    add_custom_target(check)  # dirujuk folder programs milik PocketSphinx
endif()
add_subdirectory(${pocketsphinx_SOURCE_DIR} ${PS_BIN} EXCLUDE_FROM_ALL)
# CMake-nya mengandaikan ia proyek paling atas, jadi folder header ditambahkan sendiri
target_include_directories(pocketsphinx PRIVATE ${PS_BIN})
target_include_directories(pocketsphinx PUBLIC ${pocketsphinx_SOURCE_DIR}/include ${PS_BIN}/include)
set_target_properties(pocketsphinx PROPERTIES POSITION_INDEPENDENT_CODE ON)

add_library(phones SHARED phones_jni.cpp)
target_link_libraries(phones PRIVATE pocketsphinx m)
target_link_options(phones PRIVATE "-Wl,-z,max-page-size=16384")
