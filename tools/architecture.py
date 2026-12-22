"""Conservative source boundary checks; not a replacement for compilation."""
from pathlib import Path
import re

# Strip comments and literals so examples/comments cannot hide or invent imports.
NON_CODE = re.compile(r'/\*.*?\*/|//[^\n]*|""".*?"""|"(?:\\.|[^"\\])*"', re.S)
UI = ("androidx.compose", "org.jetbrains.compose", "org.w3c.dom", "kotlinx.browser",
      "platform.UIKit", "platform.SwiftUI", "SwiftUI", "UIKit", "android.view", "android.widget",
      "androidx.lifecycle.ViewModel")
DECLARATION = re.compile(r'(?m)^\s*((?:(?:internal|public|private|expect|actual|data|sealed|enum|annotation|open|abstract|final|suspend|inline|value|const|lateinit|external|tailrec)\s+)*)(?:class|interface|object|fun|val|var|typealias)\b')


def clean(text: str) -> str:
    return NON_CODE.sub(lambda m: "\n" * m.group().count("\n"), text)


def violations(root: Path) -> list[str]:
    errors = []
    shared = root / "shared"
    sources = sorted((shared / "src").rglob("*.kt"))
    if not sources:
        return ["No shared Kotlin sources"]
    for path in sources:
        if not any(part.endswith("Main") for part in path.parts):
            continue
        code = clean(path.read_text())
        relative = path.relative_to(root)
        for prefix in UI:
            if re.search(r'(?<![\w.])' + re.escape(prefix) + r'\b', code):
                errors.append(f"{relative}: UI dependency {prefix} in shared")
        if "org.koin" in code:
            errors.append(f"{relative}: Koin must remain in androidApp")
        if re.search(r'\b(?:Home|Climate)(?:Intent|UiState|Message|Reducer|Effect)\b', code):
            errors.append(f"{relative}: Android MVI presentation in shared")
        package = re.search(r'(?m)^\s*package\s+([\w.]+)', code)
        if package is None:
            errors.append(f"{relative}: missing package")
            continue
        namespace = package.group(1)
        is_domain = ".domain." in namespace or namespace.endswith(".domain")
        # Also inspect paths: changing the package must not evade the boundary.
        if "domain" in path.parts and not is_domain:
            errors.append(f"{relative}: domain path/package mismatch")
        if is_domain:
            for imported in re.findall(r'(?m)^\s*import\s+([\w.*]+)', code):
                if not imported.startswith(("kotlin.", "kotlinx.coroutines.", "kotlinx.datetime.", "com.climatedata.domain.")):
                    errors.append(f"{relative}: forbidden domain import {imported}")
            for prefix in ("com.climatedata.data", "com.climatedata.bootstrap", "io.ktor", "kotlinx.serialization", "android.", "platform."):
                if prefix in code:
                    errors.append(f"{relative}: forbidden domain reference {prefix}")
        if ".data." in namespace or namespace.endswith(".data") or "data" in path.parts:
            for declaration in DECLARATION.finditer(code):
                before = code[:declaration.start()]
                # Constructor/function parameters and annotation arguments are
                # not top-level declarations, even before the first class body.
                if all(before.count(left) == before.count(right) for left, right in (("{", "}"), ("(", ")"), ("[", "]"))):
                    if not set(declaration.group(1).split()) & {"internal", "private"}:
                        errors.append(f"{relative}: top-level data declaration must be internal/private")
    for app in ("androidApp", "webApp", "iosApp"):
        for path in (root / app).rglob("*"):
            if path.suffix not in (".kt", ".swift"):
                continue
            code = clean(path.read_text())
            if "com.climatedata.data" in code:
                errors.append(f"{path.relative_to(root)}: presentation accesses data")
            if app != "androidApp" and "org.koin" in code:
                errors.append(f"{path.relative_to(root)}: Koin outside Android")
            if app == "androidApp" and "ViewModel" in path.name and "org.koin" in code:
                errors.append(f"{path.relative_to(root)}: ViewModel must use constructor injection")
    shared_build = shared / "build.gradle.kts"
    if shared_build.exists() and re.search(r'libs\.compose|org\.jetbrains\.compose|androidx\.compose|libs\.dom\b', shared_build.read_text()):
        errors.append("shared/build.gradle.kts: UI build dependency")
    if shared_build.exists() and re.search(r'libs\.koin|io\.insert-koin', shared_build.read_text()):
        errors.append("shared/build.gradle.kts: Koin build dependency")
    return errors
