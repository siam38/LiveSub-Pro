/*
 * JNI bridge for Telegram's TinyASR v11 static library (libtinyasr.a).
 * Package: com.siam38.livesubpro.speech.TinyAsrNative
 *
 * Threading invariant:
 * - tinyasr_models* may be shared across sequential sessions (synchronized on the Kotlin side).
 * - tinyasr_session* is strictly single-threaded per session (owned by StreamingSttEngine.captureLoop).
 * - Call nativePinToBigCores() on the capture thread prior to the first push for optimal ARM64 big-core throughput.
 */

#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "include/tinyasr.h"

static double monotonic_clock_seconds(void) {
    struct timespec ts;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) != 0) {
        return 0.0;
    }
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

/*
 * Android big.LITTLE core affinity helper from tinyasr.h.
 * Pins the calling thread to CPU cores within >= 90% of the highest cpu_capacity,
 * avoiding 40-60% big+little synchronization stalls.
 */
static int pin_to_big_cores(void) {
    int cap[CPU_SETSIZE];
    int n = 0;
    int max_cap = 0;
    int big = 0;

    for (; n < CPU_SETSIZE; n++) {
        char path[96];
        snprintf(path, sizeof(path), "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == NULL) {
            break;
        }
        if (fscanf(f, "%d", &cap[n]) != 1) {
            cap[n] = 0;
        }
        fclose(f);
        if (cap[n] > max_cap) {
            max_cap = cap[n];
        }
    }

    if (max_cap <= 0 || n <= 0) {
        return 0;
    }

    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (cap[i] * 10 >= max_cap * 9) {
            CPU_SET(i, &set);
            big++;
        }
    }

    if (big > 0) {
        if (sched_setaffinity(0, sizeof(set), &set) != 0) {
            return 0;
        }
    }
    return big;
}

static void write_error_out(JNIEnv *env, jobjectArray err_out, const char *msg) {
    if (err_out == NULL || msg == NULL || msg[0] == '\0') {
        return;
    }
    if ((*env)->GetArrayLength(env, err_out) <= 0) {
        return;
    }
    jstring jmsg = (*env)->NewStringUTF(env, msg);
    if (jmsg != NULL) {
        (*env)->SetObjectArrayElement(env, err_out, 0, jmsg);
        (*env)->DeleteLocalRef(env, jmsg);
    }
}

JNIEXPORT jint JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeVersion(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)tinyasr_version();
}

JNIEXPORT jint JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativePinToBigCores(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)pin_to_big_cores();
}

JNIEXPORT jlong JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeLoadFile(
    JNIEnv *env,
    jclass clazz,
    jstring j_asr_path,
    jstring j_vad_path,
    jobjectArray j_err_out
) {
    (void)clazz;
    if (j_asr_path == NULL || j_vad_path == NULL) {
        write_error_out(env, j_err_out, "Model or VAD path is null");
        return 0L;
    }

    const char *asr_path = (*env)->GetStringUTFChars(env, j_asr_path, NULL);
    const char *vad_path = (*env)->GetStringUTFChars(env, j_vad_path, NULL);
    if (asr_path == NULL || vad_path == NULL) {
        if (asr_path != NULL) (*env)->ReleaseStringUTFChars(env, j_asr_path, asr_path);
        if (vad_path != NULL) (*env)->ReleaseStringUTFChars(env, j_vad_path, vad_path);
        write_error_out(env, j_err_out, "Out of memory decoding model path");
        return 0L;
    }

    char err[512];
    err[0] = '\0';
    tinyasr_models *models = tinyasr_load_file(asr_path, vad_path, err, sizeof(err));

    (*env)->ReleaseStringUTFChars(env, j_asr_path, asr_path);
    (*env)->ReleaseStringUTFChars(env, j_vad_path, vad_path);

    if (models == NULL) {
        write_error_out(env, j_err_out, err[0] ? err : "tinyasr_load_file failed");
        return 0L;
    }
    return (jlong)(uintptr_t)models;
}

JNIEXPORT void JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeSetThreads(
    JNIEnv *env,
    jclass clazz,
    jlong model_ptr,
    jint threads
) {
    (void)env;
    (void)clazz;
    if (model_ptr == 0L) return;
    uint32_t count = threads > 0 ? (uint32_t)threads : 1u;
    tinyasr_set_threads((tinyasr_models *)(uintptr_t)model_ptr, count);
}

JNIEXPORT jobjectArray JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeGetLanguages(
    JNIEnv *env,
    jclass clazz,
    jlong model_ptr
) {
    (void)clazz;
    jclass str_cls = (*env)->FindClass(env, "java/lang/String");
    if (str_cls == NULL) return NULL;

    if (model_ptr == 0L) {
        return (*env)->NewObjectArray(env, 0, str_cls, NULL);
    }
    const tinyasr_models *models = (const tinyasr_models *)(uintptr_t)model_ptr;
    uint32_t count = tinyasr_lang_count(models);
    jobjectArray arr = (*env)->NewObjectArray(env, (jsize)count, str_cls, NULL);
    if (arr == NULL) return NULL;

    for (uint32_t i = 0; i < count; i++) {
        const char *code = tinyasr_lang(models, i);
        if (code != NULL) {
            jstring jcode = (*env)->NewStringUTF(env, code);
            if (jcode != NULL) {
                (*env)->SetObjectArrayElement(env, arr, (jsize)i, jcode);
                (*env)->DeleteLocalRef(env, jcode);
            }
        }
    }
    return arr;
}

JNIEXPORT void JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeFreeModel(
    JNIEnv *env,
    jclass clazz,
    jlong model_ptr
) {
    (void)env;
    (void)clazz;
    if (model_ptr == 0L) return;
    tinyasr_free((tinyasr_models *)(uintptr_t)model_ptr);
}

JNIEXPORT jlong JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeSessionNew(
    JNIEnv *env,
    jclass clazz,
    jlong model_ptr,
    jstring j_lang,
    jint beam,
    jboolean low_cpu,
    jobjectArray j_err_out
) {
    (void)clazz;
    if (model_ptr == 0L || j_lang == NULL) {
        write_error_out(env, j_err_out, "Invalid model handle or language code");
        return 0L;
    }

    const char *lang = (*env)->GetStringUTFChars(env, j_lang, NULL);
    if (lang == NULL) {
        write_error_out(env, j_err_out, "Out of memory reading language code");
        return 0L;
    }

    char err[512];
    err[0] = '\0';
    uint32_t eff_beam = beam > 0 ? (uint32_t)beam : 0u;
    tinyasr_session *session = tinyasr_session_new(
        (const tinyasr_models *)(uintptr_t)model_ptr,
        lang,
        monotonic_clock_seconds,
        eff_beam,
        low_cpu ? 1 : 0,
        err,
        sizeof(err)
    );

    (*env)->ReleaseStringUTFChars(env, j_lang, lang);

    if (session == NULL) {
        write_error_out(env, j_err_out, err[0] ? err : "tinyasr_session_new failed");
        return 0L;
    }
    return (jlong)(uintptr_t)session;
}

JNIEXPORT void JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeSessionSetContext(
    JNIEnv *env,
    jclass clazz,
    jlong session_ptr,
    jstring j_title,
    jstring j_description,
    jstring j_caption,
    jfloat score
) {
    (void)clazz;
    if (session_ptr == 0L) return;

    const char *title = j_title != NULL ? (*env)->GetStringUTFChars(env, j_title, NULL) : NULL;
    const char *desc = j_description != NULL ? (*env)->GetStringUTFChars(env, j_description, NULL) : NULL;
    const char *caption = j_caption != NULL ? (*env)->GetStringUTFChars(env, j_caption, NULL) : NULL;

    tinyasr_session_set_context(
        (tinyasr_session *)(uintptr_t)session_ptr,
        title,
        desc,
        caption,
        (float)score
    );

    if (title != NULL) (*env)->ReleaseStringUTFChars(env, j_title, title);
    if (desc != NULL) (*env)->ReleaseStringUTFChars(env, j_description, desc);
    if (caption != NULL) (*env)->ReleaseStringUTFChars(env, j_caption, caption);
}

static jbyteArray cstr_to_jbytearray(JNIEnv *env, const char *utf8) {
    if (utf8 == NULL || utf8[0] == '\0') {
        return NULL;
    }
    size_t len = strlen(utf8);
    if (len == 0) {
        return NULL;
    }
    jbyteArray arr = (*env)->NewByteArray(env, (jsize)len);
    if (arr == NULL) {
        return NULL;
    }
    (*env)->SetByteArrayRegion(env, arr, 0, (jsize)len, (const jbyte *)utf8);
    return arr;
}

JNIEXPORT jbyteArray JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeSessionPush(
    JNIEnv *env,
    jclass clazz,
    jlong session_ptr,
    jfloatArray j_pcm,
    jint count
) {
    (void)clazz;
    if (session_ptr == 0L || j_pcm == NULL || count <= 0) {
        return NULL;
    }
    jsize arr_len = (*env)->GetArrayLength(env, j_pcm);
    jsize n = count < arr_len ? count : arr_len;
    if (n <= 0) {
        return NULL;
    }

    jfloat *pcm = (*env)->GetFloatArrayElements(env, j_pcm, NULL);
    if (pcm == NULL) {
        return NULL;
    }

    const char *json = tinyasr_session_push(
        (tinyasr_session *)(uintptr_t)session_ptr,
        (const float *)pcm,
        (size_t)n
    );

    (*env)->ReleaseFloatArrayElements(env, j_pcm, pcm, JNI_ABORT);

    return cstr_to_jbytearray(env, json);
}

JNIEXPORT jbyteArray JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeSessionFinish(
    JNIEnv *env,
    jclass clazz,
    jlong session_ptr
) {
    (void)clazz;
    if (session_ptr == 0L) {
        return NULL;
    }
    const char *json = tinyasr_session_finish((tinyasr_session *)(uintptr_t)session_ptr);
    return cstr_to_jbytearray(env, json);
}

JNIEXPORT void JNICALL
Java_com_siam38_livesubpro_speech_TinyAsrNative_nativeSessionFree(
    JNIEnv *env,
    jclass clazz,
    jlong session_ptr
) {
    (void)env;
    (void)clazz;
    if (session_ptr == 0L) return;
    tinyasr_session_free((tinyasr_session *)(uintptr_t)session_ptr);
}
