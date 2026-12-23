cmake_minimum_required(VERSION 3.22)
project(xelo LANGUAGES C CXX)

add_library(runtimebootstrap SHARED RuntimeBootstrap.c)
target_link_libraries(runtimebootstrap PRIVATE dl log)

set(CMAKE_BUILD_TYPE RelWithDebInfo CACHE STRING "Build type" FORCE)
set(BUILD_SHARED_LIBS ON CACHE BOOL "Build shared libraries" FORCE)

if(ANDROID)
    set(CMAKE_POSITION_INDEPENDENT_CODE ON)
endif()

add_subdirectory(unpaircore)
add_subdirectory(Preloader)
add_subdirectory(XeloOverlay)
add_subdirectory(libHttpClient/Build/libHttpClient.Android)
add_subdirectory(xelo_motion_blur)
add_library(xelo_worldedit SHARED worldedit/WorldEdit.cpp)
target_compile_features(xelo_worldedit PRIVATE cxx_std_20)
target_include_directories(xelo_worldedit PRIVATE Preloader/src)
target_link_libraries(xelo_worldedit PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/Preloader/lib/ARM64/libGlossHook.a dl log)
target_link_options(xelo_worldedit PRIVATE "-Wl,--exclude-libs,ALL" "-Wl,-z,max-page-size=16384")
