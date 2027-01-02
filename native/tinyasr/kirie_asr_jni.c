/*
 * Kirie's bridge to tinyasr (https://github.com/dkaraush/tinyasr, Apache-2.0): the few calls the
 * Kotlin side needs, with Java strings and float arrays in and out. Handles are pointers kept in a
 * jlong. Nothing here keeps state of its own, and every function accepts 0 for its handle.
 */
#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "tinyasr.h"
#include "tinylid.h"

#define FN(name) Java_dev_kirie_launcher_voice_TinyAsrNative_##name
#define PTR(t, h) ((t *)(intptr_t)(h))

static void throw_state(JNIEnv *env, const char *message) {
    jclass c = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (c != NULL) (*env)->ThrowNew(env, c, message != NULL && message[0] != 0 ? message : "tinyasr failed");
}

static jstring utf(JNIEnv *env, const char *s) {
    return s == NULL ? NULL : (*env)->NewStringUTF(env, s);
}

/* The whole file, malloc'd; NULL when it can't be read. */
static uint8_t *read_all(const char *path, size_t *len) {
    FILE *f = fopen(path, "rb");
    if (f == NULL) return NULL;
    uint8_t *buf = NULL;
    if (fseek(f, 0, SEEK_END) == 0) {
        long size = ftell(f);
        if (size > 0 && fseek(f, 0, SEEK_SET) == 0) {
            buf = malloc((size_t)size);
            if (buf != NULL && fread(buf, 1, (size_t)size, f) != (size_t)size) {
                free(buf);
                buf = NULL;
            } else {
                *len = (size_t)size;
            }
        }
    }
    fclose(f);
    return buf;
}

JNIEXPORT jint JNICALL FN(version)(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    return (jint)tinyasr_version();
}

/* Pins the calling thread to the phone's big cores, as tinyasr.h advises; returns how many (0: unknown). */
JNIEXPORT jint JNICALL FN(pinBigCores)(JNIEnv *env, jclass cls) {
    (void)env; (void)cls;
    int cap[CPU_SETSIZE], n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == NULL) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) if (max > 0 && cap[i] * 10 >= max * 9) { CPU_SET(i, &set); big++; }
    if (big > 0 && sched_setaffinity(0, sizeof set, &set) != 0) big = 0;
    return big;
}

JNIEXPORT jlong JNICALL FN(load)(JNIEnv *env, jclass cls, jstring asr, jstring vad, jint threads) {
    (void)cls;
    const char *asr_path = (*env)->GetStringUTFChars(env, asr, NULL);
    const char *vad_path = (*env)->GetStringUTFChars(env, vad, NULL);
    char err[512] = {0};
    tinyasr_models *m = NULL;
    if (asr_path != NULL && vad_path != NULL) m = tinyasr_load_file(asr_path, vad_path, err, sizeof err);
    if (asr_path != NULL) (*env)->ReleaseStringUTFChars(env, asr, asr_path);
    if (vad_path != NULL) (*env)->ReleaseStringUTFChars(env, vad, vad_path);
    if (m == NULL) {
        throw_state(env, err);
        return 0;
    }
    tinyasr_set_threads(m, threads > 1 ? (uint32_t)threads : 1);
    return (jlong)(intptr_t)m;
}

JNIEXPORT void JNICALL FN(free)(JNIEnv *env, jclass cls, jlong models) {
    (void)env; (void)cls;
    tinyasr_free(PTR(tinyasr_models, models));
}

JNIEXPORT jobjectArray JNICALL FN(languages)(JNIEnv *env, jclass cls, jlong models) {
    (void)cls;
    const tinyasr_models *m = PTR(tinyasr_models, models);
    uint32_t n = tinyasr_lang_count(m);
    jclass string = (*env)->FindClass(env, "java/lang/String");
    if (string == NULL) return NULL;
    jobjectArray out = (*env)->NewObjectArray(env, (jsize)n, string, NULL);
    if (out == NULL) return NULL;
    for (uint32_t i = 0; i < n; i++) {
        jstring code = utf(env, tinyasr_lang(m, i));
        (*env)->SetObjectArrayElement(env, out, (jsize)i, code);
        if (code != NULL) (*env)->DeleteLocalRef(env, code);
    }
    return out;
}

JNIEXPORT jlong JNICALL FN(sessionNew)(JNIEnv *env, jclass cls, jlong models, jstring lang, jint beam) {
    (void)cls;
    const char *code = (*env)->GetStringUTFChars(env, lang, NULL);
    if (code == NULL) return 0;
    char err[512] = {0};
    tinyasr_session *s = tinyasr_session_new(PTR(tinyasr_models, models), code, NULL, beam > 0 ? (uint32_t)beam : 0, 0, err, sizeof err);
    (*env)->ReleaseStringUTFChars(env, lang, code);
    if (s == NULL) {
        throw_state(env, err);
        return 0;
    }
    return (jlong)(intptr_t)s;
}

JNIEXPORT void JNICALL FN(sessionContext)(JNIEnv *env, jclass cls, jlong session, jstring title, jstring description) {
    (void)cls;
    const char *t = title != NULL ? (*env)->GetStringUTFChars(env, title, NULL) : NULL;
    const char *d = description != NULL ? (*env)->GetStringUTFChars(env, description, NULL) : NULL;
    tinyasr_session_set_context(PTR(tinyasr_session, session), t, d, NULL, 0.0f);
    if (t != NULL) (*env)->ReleaseStringUTFChars(env, title, t);
    if (d != NULL) (*env)->ReleaseStringUTFChars(env, description, d);
}

JNIEXPORT jstring JNICALL FN(sessionPush)(JNIEnv *env, jclass cls, jlong session, jfloatArray pcm, jint count) {
    (void)cls;
    jsize len = (*env)->GetArrayLength(env, pcm);
    if (count < 0 || count > len) count = len;
    jfloat *samples = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (samples == NULL) return NULL;
    const char *events = tinyasr_session_push(PTR(tinyasr_session, session), samples, (size_t)count);
    (*env)->ReleaseFloatArrayElements(env, pcm, samples, JNI_ABORT);
    return utf(env, events);
}

JNIEXPORT jstring JNICALL FN(sessionFinish)(JNIEnv *env, jclass cls, jlong session) {
    (void)cls;
    return utf(env, tinyasr_session_finish(PTR(tinyasr_session, session)));
}

JNIEXPORT void JNICALL FN(sessionFree)(JNIEnv *env, jclass cls, jlong session) {
    (void)env; (void)cls;
    tinyasr_session_free(PTR(tinyasr_session, session));
}

JNIEXPORT jlong JNICALL FN(lidLoad)(JNIEnv *env, jclass cls, jstring lid, jstring vad) {
    (void)cls;
    const char *lid_path = (*env)->GetStringUTFChars(env, lid, NULL);
    const char *vad_path = (*env)->GetStringUTFChars(env, vad, NULL);
    TinylidModel *m = NULL;
    if (lid_path != NULL && vad_path != NULL) {
        size_t lid_len = 0, vad_len = 0;
        uint8_t *lid_bytes = read_all(lid_path, &lid_len);
        uint8_t *vad_bytes = read_all(vad_path, &vad_len);
        if (lid_bytes != NULL) m = tinylid_load(lid_bytes, lid_len);
        if (m != NULL && (vad_bytes == NULL || tinylid_set_vad(m, vad_bytes, vad_len) != 0)) {
            tinylid_free(m);
            m = NULL;
        }
        free(lid_bytes);
        free(vad_bytes);
    }
    if (lid_path != NULL) (*env)->ReleaseStringUTFChars(env, lid, lid_path);
    if (vad_path != NULL) (*env)->ReleaseStringUTFChars(env, vad, vad_path);
    if (m == NULL) {
        throw_state(env, "The language finder's files can't be read");
        return 0;
    }
    return (jlong)(intptr_t)m;
}

/* "code\tprobability", or NULL when there was no speech. */
JNIEXPORT jstring JNICALL FN(lidDetect)(JNIEnv *env, jclass cls, jlong lid, jfloatArray pcm, jint count, jstring candidates) {
    (void)cls;
    if (lid == 0) return NULL;
    jsize len = (*env)->GetArrayLength(env, pcm);
    if (count < 0 || count > len) count = len;
    const char *codes = (*env)->GetStringUTFChars(env, candidates, NULL);
    if (codes == NULL) return NULL;
    jfloat *samples = (*env)->GetFloatArrayElements(env, pcm, NULL);
    char lang[32] = {0};
    float p = 0;
    int32_t found = samples == NULL ? 0 : tinylid_detect(PTR(TinylidModel, lid), samples, (size_t)count, codes, lang, sizeof lang, &p);
    if (samples != NULL) (*env)->ReleaseFloatArrayElements(env, pcm, samples, JNI_ABORT);
    (*env)->ReleaseStringUTFChars(env, candidates, codes);
    if (found != 1) return NULL;
    char out[64];
    snprintf(out, sizeof out, "%s\t%.4f", lang, (double)p);
    return utf(env, out);
}

JNIEXPORT void JNICALL FN(lidFree)(JNIEnv *env, jclass cls, jlong lid) {
    (void)env; (void)cls;
    if (lid != 0) tinylid_free(PTR(TinylidModel, lid));
}
