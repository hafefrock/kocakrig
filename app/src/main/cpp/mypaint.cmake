# Brush Engine: libmypaint (ISC) + json-c (MIT), tanpa GLib.
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(BUILD_TESTING OFF CACHE BOOL "" FORCE)
set(BUILD_APPS OFF CACHE BOOL "" FORCE)
set(DISABLE_WERROR ON CACHE BOOL "" FORCE)
FetchContent_Declare(jsonc
    GIT_REPOSITORY https://github.com/json-c/json-c.git
    GIT_TAG json-c-0.18-20240915)
FetchContent_MakeAvailable(jsonc)

FetchContent_Declare(libmypaint
    GIT_REPOSITORY https://github.com/mypaint/libmypaint.git
    GIT_TAG v1.6.1)
FetchContent_MakeAvailable(libmypaint)

find_program(MP_PYTHON NAMES python3 REQUIRED NO_CMAKE_FIND_ROOT_PATH)
set(MP ${libmypaint_SOURCE_DIR})
set(MP_GEN ${CMAKE_CURRENT_BINARY_DIR}/mypaint-gen)
file(MAKE_DIRECTORY ${MP_GEN})
file(WRITE ${MP_GEN}/config.h "/* libmypaint dibangun tanpa autotools */\n")
# generate.py membaca brushsettings.json dari folder kerja
configure_file(${MP}/brushsettings.json ${MP_GEN}/brushsettings.json COPYONLY)
execute_process(
    COMMAND ${MP_PYTHON} ${MP}/generate.py mypaint-brush-settings-gen.h brushsettings-gen.h
    WORKING_DIRECTORY ${MP_GEN}
    RESULT_VARIABLE MP_GEN_RESULT)
if(NOT MP_GEN_RESULT EQUAL 0)
    message(FATAL_ERROR "generate.py libmypaint gagal")
endif()

add_library(mypaint SHARED
    ${MP}/brushmodes.c ${MP}/fifo.c ${MP}/helpers.c ${MP}/mypaint.c
    ${MP}/mypaint-brush.c ${MP}/mypaint-brush-settings.c ${MP}/mypaint-fixed-tiled-surface.c
    ${MP}/mypaint-mapping.c ${MP}/mypaint-matrix.c ${MP}/mypaint-rectangle.c
    ${MP}/mypaint-surface.c ${MP}/mypaint-symmetry.c ${MP}/mypaint-tiled-surface.c
    ${MP}/operationqueue.c ${MP}/rng-double.c ${MP}/tilemap.c)
# config.h milik libmypaint harus ditemukan lebih dulu daripada milik json-c
target_include_directories(mypaint BEFORE PUBLIC ${MP_GEN})
target_include_directories(mypaint PUBLIC ${MP})
target_link_libraries(mypaint PRIVATE json-c m)
target_link_options(mypaint PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,--no-undefined")

add_library(pencil SHARED pencil_jni.cpp)
target_link_libraries(pencil PRIVATE mypaint jnigraphics)
target_link_options(pencil PRIVATE "-Wl,-z,max-page-size=16384")
