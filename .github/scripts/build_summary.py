import os
import sys

KEYS = (
    "e: ", "error:", "FAILED", "FAILURE:", "Execution failed",
    "Unresolved reference", "tests completed", "BUILD ",
)
MAX_LINES = 40

out = ["## Build summary", ""]

for path in sys.argv[1:]:
    out.append(f"### {os.path.basename(path)}")
    if not os.path.exists(path):
        out.append("not produced (step did not run)")
        out.append("")
        continue
    with open(path, errors="replace") as f:
        lines = [l.rstrip() for l in f]
    picked = []
    i = 0
    while i < len(lines):
        line = lines[i]
        if "What went wrong" in line:
            picked.extend(lines[i:i + 4])
            i += 4
            continue
        if any(k in line for k in KEYS):
            picked.append(line)
        i += 1
    if not picked:
        picked = ["no errors found"]
    out.append("```")
    out.extend(picked[:MAX_LINES])
    out.append("```")
    out.append("")

text = "\n".join(out)
print(text)
summary = os.environ.get("GITHUB_STEP_SUMMARY")
if summary:
    with open(summary, "a") as f:
        f.write(text + "\n")
