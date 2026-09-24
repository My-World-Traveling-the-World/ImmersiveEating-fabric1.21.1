#!/usr/bin/env python3
# -*- coding: utf-8 -*-
r"""
核实：本 mod 自带的 19 个食物定义，在整合包实际安装的 Kaleidoscope 里是否都存在。

## 为什么必须查

`FoodDefinitionManager` 用 `BuiltInRegistries.ITEM.get(id)` 取物品。
`BuiltInRegistries.ITEM` 是 **DefaultedRegistry** —— 对未知 id
**返回 Items.AIR 而不是 null**。

而上游的判空写法是：
    Item item = BuiltInRegistries.ITEM.get(...);
    if (item != null) { init_ItemList.add(item); }     // ← 永远成立！

于是**任何解析不到的 id 都会以 AIR 的身份混进 init_ItemList**。
后果（见 GameplayEvents / InputEvents / PunchyConfigMixin）：
`init_ItemList.contains(stack.getItem())` 在**空手**时也为真
（空手的 getItem() 就是 Items.AIR）⇒ 空手右键/按 U 也会触发吃饭动画。

所以这里把每个定义里的物品 id 拿出来，到实际安装的 kaleidoscope jar
里核对是否真的存在。不存在的会变成 AIR 并污染列表。
"""
import json
import os
import re
import sys
import zipfile

JAR = r"D:\Minecraft\Plain Craft Launcher 2\.minecraft\versions\【云游四海】WAYFARING\mods\kaleidoscope_cookery-1.4.1.1-fabric+mc1.21.1.jar"
DEFS_DIR = r"D:\云游四海-Mod源码\immersive-eating-fabric\src\main\resources\assets\food\definitions"


def registered_items(jar):
    """
    从 mod jar 里找出它注册的所有物品 id。

    做法：扫 class 常量池里形如 "kaleidoscope_cookery:xxx" 的字符串
    （物品注册时会把 id 作为字符串常量写进代码）。
    这不一定等于「注册表里的全部」，但对"这个 id 存不存在"的判断足够
    —— 只要 id 出现在常量里，它就几乎必然是注册过的。
    """
    ids = set()
    pat = re.compile(rb"[a-z_]+:[a-z0-9_/]+")
    with zipfile.ZipFile(jar) as z:
        for name in z.namelist():
            if not (name.endswith(".class") or name.endswith(".json")):
                continue
            try:
                data = z.read(name)
            except Exception:
                continue
            for m in pat.finditer(data):
                s = m.group().decode("latin-1")
                if s.startswith("kaleidoscope_cookery:"):
                    ids.add(s)
    return ids


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")

    if not os.path.exists(JAR):
        print(f"❌ 找不到 kaleidoscope jar：{JAR}")
        return 1

    known = registered_items(JAR)
    print(f"从 kaleidoscope jar 提取到 {len(known)} 个 kaleidoscope_cookery:* 标识\n")

    ok, missing = [], []
    for fn in sorted(os.listdir(DEFS_DIR)):
        if not fn.endswith(".json"):
            continue
        path = os.path.join(DEFS_DIR, fn)
        try:
            data = json.load(open(path, encoding="utf-8"))
        except Exception as e:
            print(f"  ⚠ {fn}: JSON 解析失败 {e}")
            continue
        item = data.get("item")
        if not item:
            print(f"  ⚠ {fn}: 没有 item 字段")
            continue
        (ok if item in known else missing).append((fn, item))

    print("=" * 74)
    print(f"✅ 能在 kaleidoscope 里找到: {len(ok)}")
    print("=" * 74)
    for fn, item in ok:
        print(f"  {item}")
        print(f"      ({fn})")

    print()
    print("=" * 74)
    print(f"❌ 找不到（会退化成 AIR，污染 init_ItemList）: {len(missing)}")
    print("=" * 74)
    for fn, item in missing:
        print(f"  {item}")
        print(f"      ({fn})")

    print()
    if missing:
        print(f"⚠️ 有 {len(missing)} 个定义解析不到物品 → 必须加 AIR 过滤，否则空手也会触发动画")
    else:
        print("✅ 19 个定义全部有效（但仍建议加 AIR 过滤以防玩家换 Kaleidoscope 版本）")
    return 0


if __name__ == "__main__":
    sys.exit(main())
