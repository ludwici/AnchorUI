import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

public final class JavaDeclarationRanges {
    public static void main(String[] args) throws Exception {
        var reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        var paths = reader.lines().map(Path::of).toList();
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var files = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            JavacTask task = (JavacTask) compiler.getTask(null, files, diagnostics, List.of("-proc:none"), null, files.getJavaFileObjectsFromPaths(paths));
            SourcePositions positions = Trees.instance(task).getSourcePositions();
            for (CompilationUnitTree unit : task.parse()) {
                String source = unit.getSourceFile().getCharContent(true).toString();
                String path = Path.of(unit.getSourceFile().toUri()).toString();
                new TreeScanner<Void, Void>() {
                    private void emit(Tree tree, ModifiersTree modifiers, long end, String kind) {
                        long start = positions.getStartPosition(unit, tree);
                        if (start < 0 || end < start || end > source.length()) {
                            return;
                        }
                        for (AnnotationTree annotation : modifiers.getAnnotations()) {
                            long annotationStart = positions.getStartPosition(unit, annotation);
                            long annotationEnd = positions.getEndPosition(unit, annotation);
                            if (annotationStart >= start && annotationEnd >= annotationStart && source.substring((int) start, (int) annotationStart).isBlank()) {
                                start = annotationEnd;
                            } else {
                                break;
                            }
                        }
                        System.out.printf("%s\t%d\t%d\t%s%n", path, source.codePointCount(0, (int) start), source.codePointCount(0, (int) end), kind);
                    }

                    @Override
                    public Void visitClass(ClassTree tree, Void unused) {
                        if (tree.getSimpleName().length() != 0) {
                            emit(tree, tree.getModifiers(), positions.getEndPosition(unit, tree), "type");
                        }
                        return super.visitClass(tree, unused);
                    }

                    @Override
                    public Void visitMethod(MethodTree tree, Void unused) {
                        long end = tree.getBody() != null ? positions.getStartPosition(unit, tree.getBody()) : positions.getEndPosition(unit, tree);
                        if (tree.getBody() == null && end > 0 && source.charAt((int) end - 1) == ';') {
                            end--;
                        }
                        emit(tree, tree.getModifiers(), end, "method");
                        return super.visitMethod(tree, unused);
                    }
                }.scan(unit, null);
            }
            if (diagnostics.getDiagnostics().stream().anyMatch(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)) {
                diagnostics.getDiagnostics().forEach(System.err::println);
                System.exit(1);
            }
        }
    }
}
