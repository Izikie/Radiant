"""Write one searchable line per type and method in a Java source tree."""

import re

# Comments and literals can hold braces, so blank them before tracking nesting.
NOISE = re.compile(r'//[^\n]*|/\*.*?\*/|""".*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'', re.S)
ANNOTATION = re.compile(r"@(?!interface\b)[\w.]+(?:\s*\((?:[^()]|\([^()]*\))*\))?")
TYPE = re.compile(r"(?<![\w.])(?:class|interface|enum|record)\s+([A-Za-z_$][\w$]*)")
METHOD = re.compile(r"[\w$\]>?]\s+([A-Za-z_$][\w$]*)\s*\(")
CONSTRUCTOR = re.compile(r"^\s*(?:(?:public|protected|private)\s+)?([A-Za-z_$][\w$]*)\s*(\(|$)")


def blank(match):
    return re.sub(r"[^\n]", " ", match.group())


def symbols(source):
    """Yield (qualified name, line number) for declarations in a type body."""
    code = NOISE.sub(blank, source)
    types = []  # one entry per open brace: the type name, or None for any other block
    start = 0
    line = 1
    for delimiter in re.finditer(r"[{};]", code):
        declaration = ANNOTATION.sub(blank, code[start:delimiter.start()])
        token = delimiter.group()
        opened = None
        in_type = not types or types[-1] is not None
        if token != "}" and in_type:
            found = TYPE.search(declaration)
            if not found or "=" in declaration[:found.start()]:
                found = CONSTRUCTOR.match(declaration) if token == "{" and types else None
                if not found or found.group(1) != types[-1]:
                    found = METHOD.search(declaration)
                is_method = found and types and "=" not in declaration[:found.start()]
            else:
                is_method = False
                opened = found.group(1)
            if opened or is_method:
                offset = declaration.count("\n", 0, found.start(1))
                yield ".".join([name for name in types if name] + [found.group(1)]), line + offset
        if token == "{":
            types.append(opened)
        elif token == "}" and types:
            types.pop()
        line += code.count("\n", start, delimiter.end())
        start = delimiter.end()


def write_symbol_map(root, output):
    lines = []
    for path in sorted(root.rglob("*.java")):
        relative = path.relative_to(root).as_posix()
        for name, line in symbols(path.read_text(encoding="utf-8", errors="replace")):
            lines.append(f"{name} {relative}:{line}\n")
    output.write_text("".join(lines), encoding="utf-8")
    return len(lines)
