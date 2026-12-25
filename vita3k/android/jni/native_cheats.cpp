// Vita3K emulator project
// Copyright (C) 2026 Vita3K team
//
// This program is free software; you can redistribute it and/or modify
// it under the terms of the GNU General Public License as published by
// the Free Software Foundation; either version 2 of the License, or
// (at your option) any later version.
//
// This program is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
// GNU General Public License for more details.
//
// You should have received a copy of the GNU General Public License along
// with this program; if not, write to the Free Software Foundation, Inc.,
// 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA.

#include "android_state.h"

#include <cheat/cheat.h>
#include <cheat/functions.h>
#include <config/config.h>
#include <config/functions.h>
#include <config/settings.h>
#include <io/state.h>
#include <kernel/state.h>

#include <jni.h>

#include <string>

namespace {

struct CheatEntryFields {
    jmethodID ctor = nullptr;
    jfieldID index = nullptr;
    jfieldID name = nullptr;
    jfieldID enabled = nullptr;
    jfieldID enabled_on_boot = nullptr;
    jfieldID broken = nullptr;
    jfieldID code_preview = nullptr;
};

bool resolve_cheat_entry_fields(JNIEnv *env, jclass entry_class, CheatEntryFields &fields) {
    fields.ctor = env->GetMethodID(entry_class, "<init>", "()V");
    fields.index = env->GetFieldID(entry_class, "index", "I");
    fields.name = env->GetFieldID(entry_class, "name", "Ljava/lang/String;");
    fields.enabled = env->GetFieldID(entry_class, "enabled", "Z");
    fields.enabled_on_boot = env->GetFieldID(entry_class, "enabledOnBoot", "Z");
    fields.broken = env->GetFieldID(entry_class, "broken", "Z");
    fields.code_preview = env->GetFieldID(entry_class, "codePreview", "Ljava/lang/String;");
    return fields.ctor && fields.index && fields.name && fields.enabled && fields.enabled_on_boot && fields.broken && fields.code_preview;
}

std::string build_code_preview(const cheat::Cheat &cheat) {
    std::string preview;
    for (size_t i = 0; i < cheat.lines.size(); ++i) {
        if (i > 0)
            preview.push_back('\n');
        preview += cheat::format_code_line(cheat.lines[i]);
    }
    return preview;
}

cheat::JitInvalidate make_jit_invalidate(EmuEnvState &emuenv) {
    return [&emuenv](uint32_t address, size_t size) {
        emuenv.kernel.invalidate_jit_cache(address, size);
    };
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_org_vita3k_emulator_NativeLib_isCheatsMasterEnabled(JNIEnv *, jclass) {
    auto *emuenv = get_emuenv();
    if (!emuenv)
        return JNI_FALSE;

    return emuenv->cfg.enable_cheats ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_org_vita3k_emulator_NativeLib_setCheatsMasterEnabled(JNIEnv *, jclass, jboolean enabled) {
    auto *emuenv = get_emuenv();
    if (!emuenv)
        return JNI_FALSE;

    const bool value = (enabled == JNI_TRUE);
    emuenv->cfg.enable_cheats = value;
    cheat::set_enabled(emuenv->cheat, value, emuenv->mem, make_jit_invalidate(*emuenv));
    config::save_current_config(emuenv->cfg, emuenv->config_path, {});
    return JNI_TRUE;
}

JNIEXPORT jstring JNICALL
Java_org_vita3k_emulator_NativeLib_getLoadedCheatFilePath(JNIEnv *env, jclass) {
    auto *emuenv = get_emuenv();
    if (!emuenv)
        return env->NewStringUTF("");

    const auto file = cheat::snapshot(emuenv->cheat);
    if (!file.path.empty())
        return env->NewStringUTF(file.path.string().c_str());

    // Return expected cheats directory path so the UI can show where to place <TITLE_ID>.psv
    return env->NewStringUTF(emuenv->cheat_path.string().c_str());
}

JNIEXPORT jobjectArray JNICALL
Java_org_vita3k_emulator_NativeLib_getLoadedCheatEntries(JNIEnv *env, jclass) {
    jclass entry_class = env->FindClass("org/vita3k/emulator/data/NativeCheatEntry");
    if (!entry_class)
        return nullptr;

    CheatEntryFields fields{};
    if (!resolve_cheat_entry_fields(env, entry_class, fields))
        return env->NewObjectArray(0, entry_class, nullptr);

    auto *emuenv = get_emuenv();
    if (!emuenv)
        return env->NewObjectArray(0, entry_class, nullptr);

    const auto file = cheat::snapshot(emuenv->cheat);
    const auto count = static_cast<jsize>(file.cheats.size());
    jobjectArray result = env->NewObjectArray(count, entry_class, nullptr);
    if (!result)
        return nullptr;

    for (jsize i = 0; i < count; ++i) {
        const auto &c = file.cheats[static_cast<size_t>(i)];
        jobject obj = env->NewObject(entry_class, fields.ctor);
        if (!obj)
            continue;

        jstring jname = env->NewStringUTF(c.name.c_str());
        const std::string preview = build_code_preview(c);
        jstring jpreview = env->NewStringUTF(preview.c_str());

        env->SetIntField(obj, fields.index, i);
        env->SetObjectField(obj, fields.name, jname);
        env->SetBooleanField(obj, fields.enabled, c.enabled ? JNI_TRUE : JNI_FALSE);
        env->SetBooleanField(obj, fields.enabled_on_boot, c.enabled_on_boot ? JNI_TRUE : JNI_FALSE);
        env->SetBooleanField(obj, fields.broken, c.broken ? JNI_TRUE : JNI_FALSE);
        env->SetObjectField(obj, fields.code_preview, jpreview);

        env->SetObjectArrayElement(result, i, obj);
        env->DeleteLocalRef(jname);
        env->DeleteLocalRef(jpreview);
        env->DeleteLocalRef(obj);
    }

    return result;
}

JNIEXPORT jboolean JNICALL
Java_org_vita3k_emulator_NativeLib_setCheatEnabled(JNIEnv *, jclass, jint index, jboolean enabled) {
    auto *emuenv = get_emuenv();
    if (!emuenv || index < 0)
        return JNI_FALSE;

    cheat::set_cheat_enabled(
        emuenv->cheat,
        static_cast<size_t>(index),
        enabled == JNI_TRUE,
        emuenv->mem,
        make_jit_invalidate(*emuenv));
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_org_vita3k_emulator_NativeLib_setAllCheatsEnabled(JNIEnv *, jclass, jboolean enabled) {
    auto *emuenv = get_emuenv();
    if (!emuenv)
        return JNI_FALSE;

    cheat::set_all_cheats_enabled(
        emuenv->cheat,
        enabled == JNI_TRUE,
        emuenv->mem,
        make_jit_invalidate(*emuenv));
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_org_vita3k_emulator_NativeLib_saveCheats(JNIEnv *, jclass) {
    auto *emuenv = get_emuenv();
    if (!emuenv)
        return JNI_FALSE;

    return cheat::save(emuenv->cheat) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_org_vita3k_emulator_NativeLib_reloadCheats(JNIEnv *, jclass) {
    auto *emuenv = get_emuenv();
    if (!emuenv)
        return JNI_FALSE;

    const std::string title_id = emuenv->io.title_id;
    if (title_id.empty())
        return JNI_FALSE;

    return cheat::reload(
        emuenv->cheat,
        emuenv->cheat_path,
        title_id,
        emuenv->mem,
        make_jit_invalidate(*emuenv))
        ? JNI_TRUE
        : JNI_FALSE;
}

} // extern "C"
