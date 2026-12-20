cmake_minimum_required(VERSION 3.22.1)
project(graphti)

add_subdirectory(${CMAKE_CURRENT_LIST_DIR}/../../../../core ${CMAKE_BINARY_DIR}/graphti_core)

add_library(graphti SHARED graphti_jni.cpp)
target_link_libraries(graphti graphti_core log)
target_link_options(graphti PRIVATE "-Wl,-z,max-page-size=16384")
