// JNI bridge between com.au12.graphti.core.NativeCore and the Graphti core.
#include <jni.h>
#include <string>
#include "graphti_core.h"

#define FN(ret, name) extern "C" JNIEXPORT ret JNICALL Java_com_au12_graphti_core_NativeCore_##name

static std::string str(JNIEnv *env, jstring s) {
    if (s == nullptr) return "";
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string out(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

FN(jint, open)(JNIEnv *env, jobject, jstring path) { return gt_open(str(env, path).c_str()); }
FN(void, close)(JNIEnv *, jobject) { gt_close(); }
FN(jboolean, isOpen)(JNIEnv *, jobject) { return gt_is_open() ? JNI_TRUE : JNI_FALSE; }
FN(jstring, model)(JNIEnv *env, jobject) { return env->NewStringUTF(gt_model()); }
FN(jstring, osVersion)(JNIEnv *env, jobject) { return env->NewStringUTF(gt_os_version()); }
FN(void, turnOn)(JNIEnv *, jobject) { gt_turn_on(); }
FN(void, runMicros)(JNIEnv *, jobject, jlong micros) { gt_run_micros(micros); }
FN(jboolean, isIdle)(JNIEnv *, jobject) { return gt_is_idle() ? JNI_TRUE : JNI_FALSE; }
FN(void, key)(JNIEnv *, jobject, jint group, jint bit, jboolean down) { gt_key(group, bit, down ? 1 : 0); }

FN(jboolean, lcdGray)(JNIEnv *env, jobject, jbyteArray out) {
    if (out == nullptr || env->GetArrayLength(out) < GT_LCD_W * GT_LCD_H) return JNI_FALSE;
    uint8_t buf[GT_LCD_W * GT_LCD_H];
    int on = gt_lcd_gray(buf);
    env->SetByteArrayRegion(out, 0, GT_LCD_W * GT_LCD_H, reinterpret_cast<const jbyte *>(buf));
    return on ? JNI_TRUE : JNI_FALSE;
}

FN(jboolean, lcdMono)(JNIEnv *env, jobject, jbyteArray out) {
    if (out == nullptr || env->GetArrayLength(out) < GT_LCD_W * GT_LCD_H) return JNI_FALSE;
    uint8_t buf[GT_LCD_W * GT_LCD_H];
    int on = gt_lcd_mono(buf);
    env->SetByteArrayRegion(out, 0, GT_LCD_W * GT_LCD_H, reinterpret_cast<const jbyte *>(buf));
    return on ? JNI_TRUE : JNI_FALSE;
}

FN(jint, lcdContrast)(JNIEnv *, jobject) { return gt_lcd_contrast(); }
FN(jint, peek)(JNIEnv *, jobject, jint addr) { return gt_peek(static_cast<uint16_t>(addr)); }
FN(void, poke)(JNIEnv *, jobject, jint addr, jint value) { gt_poke(static_cast<uint16_t>(addr), static_cast<uint8_t>(value)); }

FN(jbyteArray, peekBlock)(JNIEnv *env, jobject, jint addr, jint len) {
    if (len < 0 || len > 65536) return nullptr;
    jbyteArray out = env->NewByteArray(len);
    if (out == nullptr) return nullptr;
    std::string buf(static_cast<size_t>(len), '\0');
    gt_peek_block(static_cast<uint16_t>(addr), reinterpret_cast<uint8_t *>(&buf[0]), len);
    env->SetByteArrayRegion(out, 0, len, reinterpret_cast<const jbyte *>(buf.data()));
    return out;
}

FN(jint, saveState)(JNIEnv *env, jobject, jstring path) { return gt_save_state(str(env, path).c_str()); }
FN(jint, loadState)(JNIEnv *env, jobject, jstring path) { return gt_load_state(str(env, path).c_str()); }
FN(jint, sendFile)(JNIEnv *env, jobject, jstring path) { return gt_send_file(str(env, path).c_str()); }
FN(jint, writeDemoRom)(JNIEnv *env, jobject, jstring path) { return gt_write_demo_rom(str(env, path).c_str()); }

FN(jint, varsRead)(JNIEnv *, jobject) { return gt_vars_read(); }

/** Name, type, size and archived flag of variable i, as "name\ttype\tsize\tarchived", or null. */
FN(jstring, varInfo)(JNIEnv *env, jobject, jint i) {
    char name[64]; int type = 0, size = 0, archived = 0;
    if (gt_var_info(i, name, sizeof(name), &type, &size, &archived) != 0) return nullptr;
    std::string out = std::string(name) + "\t" + std::to_string(type) + "\t" + std::to_string(size) + "\t" + std::to_string(archived);
    return env->NewStringUTF(out.c_str());
}

FN(jint, varExport)(JNIEnv *env, jobject, jint i, jstring path) { return gt_var_export(i, str(env, path).c_str()); }
