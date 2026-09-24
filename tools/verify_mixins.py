#!/usr/bin/env python3
# -*- coding: utf-8 -*-
r"""
静态核实：mixin 的注入目标是否被正确 remap。

## 为什么需要这个

本移植的 mixin 全部用**字符串**指定目标方法：
    @Inject(method = "onScroll", ...)      ← MouseHandler 的私有方法
    @Inject(method = "startUseItem", ...)  ← Minecraft 的私有方法

这些**私有方法名在 intermediary 里会被改名**（Minecraft 的 public 方法名
在 intermediary 里保留，但 private 的不保留 —— 这也正是需要 remap 的原因）。

如果 Loom 没把它们 remap 成 intermediary 名，运行时 Mixin 会找不到目标，
**静默失效**（因为本工程的注入都带 require = 0），
表现就是"功能没生效但也不报错"——极难排查。

## 做法

1. 从 1.21.1 官方映射表读出每个目标方法的 **intermediary 名**
2. 从编译产物的 class 文件里读出 `@Inject` 注解的 `method` 字符串
3. 比对：注解里应该已经是 intermediary 名
"""
import os
import re
import sys

OUT = r"C:\Users\18364\AppData\Local\Temp\iechk"
MAP = os.path.join(
    os.environ["USERPROFILE"],
    r".gradle\caches\fabric-loom\1.21.1\loom.mappings.1_21_1.layered+hash.2198-v2\mappings.tiny",
)

# 本工程用到的注入目标：(宿主类官方名, 方法名官方, 参数个数)
TARGETS = [
    ("net/minecraft/client/MouseHandler", "onScroll", 3),
    ("net/minecraft/client/MouseHandler", "onPress", 4),
    ("net/minecraft/client/Minecraft", "startUseItem", 0),
    ("net/minecraft/client/KeyboardHandler", "keyPress", 5),
    ("net/minecraft/client/Camera", "setup", 5),
    ("net/minecraft/client/renderer/ItemInHandRenderer", None, 0),  # 只是字段
]

MIXIN_FILES = [
    "CameraShakeMixin", "MouseHandlerMixin", "MinecraftUseItemMixin",
    "KeyboardHandlerMixin", "ItemRendererMixin", "ClientPackSourceMixin",
    "PlayerRendererMixin", "PunchyConfigMixin",
]


def load_mapping():
    """返回 {(类官方名, 方法官方名, 参数数): intermediary名}。"""
    out = {}
    cur_class = None
    with open(MAP, encoding="utf-8", errors="replace") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if p[0] == "c" and len(p) >= 4:
                cur_class = p[3]
            elif p[0] == "m" and len(p) >= 4 and cur_class:
                # m <descriptor> <intermediary> <official>
                desc, inter, official = p[1], p[2], p[3]
                nargs = desc.count(";") + desc.count("I") + desc.count("J") \
                    + desc.count("F") + desc.count("D") + desc.count("Z") \
                    + desc.count("B") + desc.count("S") + desc.count("C") \
                    + desc.count("[")  # 粗估，够用
                # 更准确：数参数个数
                inner = desc[1:desc.index(")")]
                cnt = 0
                i = 0
                while i < len(inner):
                    c = inner[i]
                    if c == "[":
                        i += 1
                        continue
                    if c == "L":
                        i = inner.index(";", i) + 1
                    else:
                        i += 1
                    cnt += 1
                out[(cur_class, official, cnt)] = inter
    return out


def read_class_strings(path):
    """粗暴提取 class 常量池里的可打印字符串。"""
    data = open(path, "rb").read()
    return set(m.group().decode("latin-1")
               for m in re.finditer(rb"[\x20-\x7e]{3,80}", data))


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    mapping = load_mapping()
    print(f"映射表条目: {len(mapping)}\n")

    print("=" * 78)
    print("① 注入目标的 intermediary 名（从 1.21.1 映射表读出）")
    print("=" * 78)
    expected = {}
    for cls, meth, argc in TARGETS:
        if meth is None:
            continue
        key = (cls, meth, argc)
        inter = mapping.get(key)
        expected[(cls, meth)] = inter
        flag = "★ 需要 remap" if inter and inter != meth else "✅ 名字不变"
        print(f"  {cls.split('/')[-1]}.{meth}({argc} 参)")
        print(f"      official={meth}  intermediary={inter}   {flag}")
    print()

    print("=" * 78)
    print("② 编译产物里实际出现的注解字符串")
    print("=" * 78)
    all_strings = set()
    for mf in MIXIN_FILES:
        p = os.path.join(OUT, "io/github/memorytoame/immersiveeating/fabric/mixin", mf + ".class")
        if os.path.exists(p):
            all_strings |= read_class_strings(p)

    interesting = sorted(s for s in all_strings
                         if s in ("onScroll", "onPress", "startUseItem", "keyPress",
                                  "setup", "populatePackList", "renderStatic", "isModEnabled")
                         or re.fullmatch(r"method_\d+", s))
    for s in interesting:
        print(f"  {s}")
    print()

    print("=" * 78)
    print("③ 判定")
    print("=" * 78)
    problems = []
    for (cls, meth), inter in expected.items():
        if inter is None:
            continue
        # 官方名没出现、且 intermediary 名出现了 → 已被 remap（正确）
        official_present = meth in all_strings
        inter_present = inter in all_strings
        if official_present and not inter_present and inter != meth:
            problems.append((cls, meth, inter))
            print(f"  ❌ {cls.split('/')[-1]}.{meth}: 注解里仍是官方名，"
                  f"Mixin 运行时找不到（应为 {inter}）")
        else:
            print(f"  ✅ {cls.split('/')[-1]}.{meth}: "
                  f"{'已 remap 为 ' + str(inter) if inter != meth else '名字不变，无需 remap'}")

    print()
    if problems:
        print(f"⚠️ 有 {len(problems)} 个目标未正确 remap")
    else:
        print("✅ 全部注入目标已正确 remap（或无需 remap）")


if __name__ == "__main__":
    main()
