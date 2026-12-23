#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>

#define LOG_TAG "RuntimeBootstrap"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// Link the entire graph before Java initializes any of its libraries. In 26.70,
// libc++ must resolve allocation and deallocation through the same allocator.
JNIEXPORT void JNICALL
Java_com_origin_launcher_Launcher_GamePackageManager_linkRuntime(
        JNIEnv *env, jobject self, jstring libraryPath) {
    (void)self;
    if (!env || !libraryPath) return;

    const char *path = (*env)->GetStringUTFChars(env, libraryPath, NULL);
    if (!path) return;

    dlerror(); // Clear previous errors
    void *handle = dlopen(path, RTLD_NOW | RTLD_GLOBAL);

    if (!handle) {
        const char *error = dlerror();
        LOGE("dlopen failed for %s: %s", path, error ? error : "unknown error");
        if (!(*env)->ExceptionCheck(env)) {
            jclass type = (*env)->FindClass(env, "java/lang/UnsatisfiedLinkError");
            if (type) {
                (*env)->ThrowNew(env, type, error ? error : "Minecraft runtime link failed");
            }
        }
    }
    (*env)->ReleaseStringUTFChars(env, libraryPath, path);
}
