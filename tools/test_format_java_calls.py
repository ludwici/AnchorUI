import tempfile
import unittest
from pathlib import Path

from format_java_calls import declaration_ranges, one_line_declarations


class DeclarationFormattingTest(unittest.TestCase):
    def test_headers_and_annotations(self):
        source = """@Deprecated
class Example<T>
        implements Runnable {
    private record Row(String name,
                       int value) {
    }

    @Override
    public void run(
    ) {
        if (true
                && false) {
            return;
        }
    }

    public Example(
            T value) {
    }

    interface Api {
        <T> T method(T value,
                     int count)
                throws Exception;
    }

    private void keep(String value, // intentional comment
                      int count) {
    }

    String text = """
        source += '"""' + '\n        literal\\n\\n        ' + '"""' + ';\n}\n'
        with tempfile.TemporaryDirectory() as directory:
            file = Path(directory) / "Example.java"
            file.write_text(source, encoding="utf-8")
            formatted, count = one_line_declarations(source, declaration_ranges([file])[file.resolve()])
            self.assertEqual(5, count)
            self.assertIn("@Deprecated\nclass Example<T> implements Runnable {", formatted)
            self.assertIn("private record Row(String name, int value) {", formatted)
            self.assertIn("@Override\n    public void run() {", formatted)
            self.assertIn("public Example(T value) {", formatted)
            self.assertIn("<T> T method(T value, int count) throws Exception;", formatted)
            self.assertIn("if (true\n                && false)", formatted)
            self.assertIn("// intentional comment\n", formatted)
            self.assertIn('"""\n        literal\\n\\n        """', formatted)
            file.write_text(formatted, encoding="utf-8")
            self.assertEqual((formatted, 0), one_line_declarations(formatted, declaration_ranges([file])[file.resolve()]))


if __name__ == "__main__":
    unittest.main()
