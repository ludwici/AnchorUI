#!/usr/bin/env python3
"""Use explicit Java imports instead of qualified class names in source bodies."""
import argparse
import difflib
import json
import re
from pathlib import Path

from format_java_calls import lex

PACKAGE = re.compile(r"(?m)^package\s+([\w.]+);")
IMPORT = re.compile(r"(?m)^import\s+(static\s+)?([\w.*$]+);[ \t]*\n")
QUALIFIED = re.compile(r"(?<![\w$.])((?:java|javax|com|net|org|io|it|joptsimple)(?:\.[a-z_$][\w$]*)*\.[A-Z][\w$]*)\b")
TYPE_DECLARATION = re.compile(r"\b(?:class|interface|enum|record)\s+([A-Z][\w$]*)")


def normalize(source, local_types):
    masked, _ = lex(source)
    package_match = PACKAGE.search(masked)
    if not package_match:
        return source
    package = package_match.group(1)
    imports = list(IMPORT.finditer(masked))
    body_start = imports[-1].end() if imports else package_match.end()
    body = masked[body_start:]
    names = {}
    for entry in imports:
        if not entry.group(1) and not entry.group(2).endswith(".*"):
            names[entry.group(2).rsplit(".", 1)[-1]] = entry.group(2)
    candidates = {}
    for match in QUALIFIED.finditer(body):
        full = match.group(1)
        simple = full.rsplit(".", 1)[-1]
        candidates.setdefault(simple, set()).add(full)
    declared = set(TYPE_DECLARATION.findall(body))
    replacements = []
    added = set()
    for match in QUALIFIED.finditer(body):
        full = match.group(1)
        namespace, simple = full.rsplit(".", 1)
        if len(candidates[simple]) != 1:
            continue
        if simple in names and names[simple] != full:
            continue
        if simple in declared and namespace != package:
            continue
        if simple in local_types.get(package, set()) and namespace != package:
            continue
        # If the simple name is already present, its resolution must be known.
        bare = re.search(r"(?<![\w$.])" + re.escape(simple) + r"\b", body)
        if bare and names.get(simple) != full and namespace != package and namespace != "java.lang":
            continue
        if namespace != package and namespace != "java.lang" and names.get(simple) != full:
            added.add(full)
        replacements.append((body_start + match.start(), body_start + match.end(), simple))
    output = source
    for start, end, replacement in reversed(replacements):
        output = output[:start] + replacement + output[end:]
    seen = set()
    for entry in reversed(imports):
        key = (bool(entry.group(1)), entry.group(2))
        if key in seen:
            output = output[:entry.start()] + output[entry.end():]
        seen.add(key)
    if added:
        current, _ = lex(output)
        existing = list(IMPORT.finditer(current))
        normal = [entry for entry in existing if not entry.group(1)]
        if normal:
            at = normal[-1].end()
            insertion = "".join("import " + name + ";\n" for name in sorted(added))
        elif existing:
            at = existing[0].start()
            insertion = "".join("import " + name + ";\n" for name in sorted(added)) + "\n"
        else:
            at = PACKAGE.search(current).end()
            insertion = "\n\n" + "\n".join("import " + name + ";" for name in sorted(added))
        output = output[:at] + insertion + output[at:]
    return output


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--report-edits", action="store_true")
    parser.add_argument("--root", type=Path, default=Path("src"))
    options = parser.parse_args()
    files = sorted(options.root.rglob("*.java"))
    originals = {file: file.read_text(encoding="utf-8") for file in files}
    local_types = {}
    for file, source in originals.items():
        package = PACKAGE.search(lex(source)[0])
        if package:
            local_types.setdefault(package.group(1), set()).add(file.stem)
    count = 0
    for file, source in originals.items():
        formatted = normalize(source, local_types)
        if formatted == source:
            continue
        count += 1
        print(file)
        if options.report_edits:
            old = source.splitlines(keepends=True)
            new = formatted.splitlines(keepends=True)
            edits = [(a, b, "".join(new[c:d])) for tag, a, b, c, d in difflib.SequenceMatcher(None, old, new, autojunk=False).get_opcodes() if tag != "equal"]
            print("IMPORT_EDIT\t" + json.dumps({"path": file.as_posix(), "edits": edits}, ensure_ascii=True))
        if not options.check:
            file.write_text(formatted, encoding="utf-8", newline="")
    print(f"Java imports: {count} files need changes")
    return int(options.check and count != 0)


if __name__ == "__main__":
    raise SystemExit(main())
