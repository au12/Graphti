cmake_minimum_required(VERSION 3.18)
project(graphti_core C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

set(WB ${CMAKE_CURRENT_LIST_DIR}/third_party/wabbitemu)
file(GLOB WB_SOURCES ${WB}/core/*.c ${WB}/hardware/*.c ${WB}/interface/*.c ${WB}/utilities/*.c ${WB}/utilities/*.cpp)
# Wabbitemu is written as C that is compiled as C++.
set_source_files_properties(${WB_SOURCES} PROPERTIES LANGUAGE CXX)

add_library(graphti_core STATIC
	${WB_SOURCES}
	${CMAKE_CURRENT_LIST_DIR}/src/graphti_core.cpp
	${CMAKE_CURRENT_LIST_DIR}/src/stubs.cpp)
target_include_directories(graphti_core
	PUBLIC ${CMAKE_CURRENT_LIST_DIR}/src
	PRIVATE ${WB} ${WB}/core ${WB}/hardware ${WB}/interface ${WB}/utilities)
if(ANDROID)
	target_compile_definitions(graphti_core PRIVATE _ANDROID GRAPHTI)
else()
	target_compile_definitions(graphti_core PRIVATE _LINUX GRAPHTI)
endif()
# Wabbitemu was written for x86, where plain `char` is signed. On ARM (every Android phone) it is
# unsigned, and the emulated CPU then misbehaves: the screen stays blank and the OS never settles.
# Force signed char everywhere; graphti_core.cpp refuses to build without it.
target_compile_options(graphti_core PRIVATE -fsigned-char)
# The vendored code predates current compilers: silence its warnings and allow its narrowing initialisers.
if(CMAKE_CXX_COMPILER_ID MATCHES "Clang")
	target_compile_options(graphti_core PRIVATE -w -Wno-c++11-narrowing -Wno-error=narrowing)
else()
	target_compile_options(graphti_core PRIVATE -w -fpermissive)
endif()

if(NOT ANDROID)
	enable_testing()
	add_executable(core_tests ${CMAKE_CURRENT_LIST_DIR}/tests/core_tests.cpp)
	target_link_libraries(core_tests graphti_core)
	add_test(NAME core_tests COMMAND core_tests)
endif()

# The JNI library for the build machine, so the JVM unit tests can drive the real core.
option(GRAPHTI_HOST_JNI "Build the JNI library for the host" OFF)
if(GRAPHTI_HOST_JNI AND NOT ANDROID)
	find_package(JNI REQUIRED)
	add_library(graphti SHARED ${CMAKE_CURRENT_LIST_DIR}/../app/src/main/cpp/graphti_jni.cpp)
	target_include_directories(graphti PRIVATE ${JNI_INCLUDE_DIRS})
	target_link_libraries(graphti graphti_core)
endif()
