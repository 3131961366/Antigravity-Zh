#!/usr/bin/env python3
"""生成译文载荷 assets/translations.bin.gz。

源文件：tools/translations.tsv（制表符分隔，UTF-8）
  列：resource_id（十进制或 0x 十六进制）、resource_name、english、chinese
  以 # 开头的行与空行忽略；resource_name / english 仅作参考（可留空，不参与打包），
  chinese 不可为空，中文里如需制表符/换行请用 \\t / \\n 转义。

输出二进制格式（与 MainHook.java 解析一致，大端）：
  int 条数，随后每条 int 资源ID + unsigned short 字节长度 + UTF-8 文本，
  整体 gzip 压缩（mtime=0，保证可复现）。

用法：
  python3 tools/build_translations.py            # 生成 app/src/main/assets/translations.bin.gz
  python3 tools/build_translations.py --check    # 只校验源文件与现有资产是否一致
  python3 tools/build_translations.py --from-payload tools/translations_payload.json
      # 从旧版 base64 载荷 JSON 重建 translations.tsv（迁移用）
"""
import argparse, base64, gzip, json, struct, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TSV = ROOT / "tools" / "translations.tsv"
ASSET = ROOT / "app" / "src" / "main" / "assets" / "translations.bin.gz"

def unescape(s):
    return s.replace("\\t", "\t").replace("\\n", "\n").replace("\\\\", "\\")

def escape(s):
    return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

def read_tsv(path):
    entries, seen = [], set()
    for lineno, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) < 4:
            sys.exit(f"{path}:{lineno}: 需要 4 列（id/name/en/zh），实际 {len(parts)} 列")
        rid = int(parts[0].strip(), 0)
        zh = unescape(parts[3])
        if not zh:
            sys.exit(f"{path}:{lineno}: 中文译文为空")
        if rid in seen:
            sys.exit(f"{path}:{lineno}: 资源 ID 重复 {rid:#x}")
        seen.add(rid)
        entries.append((rid, zh))
    return entries

def pack(entries):
    out = [struct.pack(">i", len(entries))]
    for rid, zh in entries:
        b = zh.encode("utf-8")
        if len(b) > 0xFFFF:
            sys.exit(f"译文过长（>65535 字节）: {rid:#x}")
        out.append(struct.pack(">iH", rid, len(b)) + b)
    return gzip.compress(b"".join(out), compresslevel=9, mtime=0)

def unpack(data):
    raw = gzip.decompress(data)
    (count,) = struct.unpack_from(">i", raw, 0)
    off, entries = 4, []
    for _ in range(count):
        rid, length = struct.unpack_from(">iH", raw, off)
        off += 6
        entries.append((rid, raw[off:off + length].decode("utf-8")))
        off += length
    if off != len(raw):
        sys.exit(f"载荷尾部有多余字节: consumed={off} total={len(raw)}")
    return entries

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--check", action="store_true", help="校验 TSV 与现有资产条目一致，不写文件")
    ap.add_argument("--from-payload", metavar="JSON", help="从旧 base64 载荷 JSON 重建 translations.tsv")
    args = ap.parse_args()

    if args.from_payload:
        payload = json.loads(Path(args.from_payload).read_text(encoding="utf-8"))
        entries = unpack(base64.b64decode(payload["b64"]))
        lines = ["# resource_id\tresource_name\tenglish\tchinese",
                 "# resource_name / english 待补（可用 aapt2 dump resources 从原版 APK 补齐）"]
        lines += [f"{rid}\t\t\t{escape(zh)}" for rid, zh in entries]
        TSV.write_text("\n".join(lines) + "\n", encoding="utf-8")
        print(f"wrote {TSV} entries={len(entries)}")
        return

    entries = read_tsv(TSV)
    print(f"source entries={len(entries)}")
    if args.check:
        current = unpack(ASSET.read_bytes())
        if dict(current) != dict(entries):
            sys.exit(f"不一致: asset entries={len(current)} tsv entries={len(entries)}")
        print(f"check ok: asset entries={len(current)} 与 TSV 一致")
        return
    ASSET.parent.mkdir(parents=True, exist_ok=True)
    ASSET.write_bytes(pack(entries))
    verify = unpack(ASSET.read_bytes())
    assert dict(verify) == dict(entries)
    print(f"wrote {ASSET} entries={len(verify)}")

if __name__ == "__main__":
    main()
