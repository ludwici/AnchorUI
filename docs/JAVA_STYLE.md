# Java source formatting

Within Java method and function bodies, write complete method and constructor
**invocations on one physical line**, including calls with several arguments
and nested calls. Long invocation lines are intentional.

For example:

```java
WidgetAnimation animation = WidgetAnimation.parse(placed.style().resolvedSettings, document.animation, placed.context());
```

Class, interface, enum and record headers, method and constructor declarations
(including parameters, generic types, extends, implements and throws clauses)
are also written on one physical line. Long declaration lines are intentional.
Keep standalone annotations on their own lines, and preserve comments and text
block (`"""`) contents. The declaration scan uses the JDK compiler parser (Java 21)
without resolving project dependencies.

Run the formatter after editing Java files:

```bash
python3 tools/format_java_calls.py
```

Check formatting without modifying source files:

```bash
python3 tools/format_java_calls.py --check
```

The build workflow runs the same check before Gradle. Commits containing
only documentation (`docs/**`, `*.md`, `*.mdx`, `*.adoc`, `*.rst`)
do not start automatic Build workflows. Mixed Java and documentation
commits still start CI. You can always run CI manually from GitHub Actions.

Use explicit imports for Java types rather than fully qualified class names in
method bodies or declarations. Keep a qualified name only when simple names
conflict or resolution cannot be established safely. Avoid duplicate imports.
Run `python3 tools/normalize_java_imports.py` to normalize imports; CI checks
with `--check`.
