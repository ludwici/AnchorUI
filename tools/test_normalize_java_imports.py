import unittest

from normalize_java_imports import normalize


class ImportNormalizationTest(unittest.TestCase):
    def test_imports_and_literals(self):
        source = '''package example;

import java.util.List;
import java.util.List;

class Example {
    Object x = java.util.List.of(com.google.gson.JsonNull.INSTANCE);
    String s = "java.util.Map";
    // java.util.Set
}
'''
        formatted = normalize(source, {})
        self.assertEqual(1, formatted.count("import java.util.List;"))
        self.assertIn("import com.google.gson.JsonNull;", formatted)
        self.assertIn("List.of(JsonNull.INSTANCE)", formatted)
        self.assertIn('"java.util.Map"', formatted)
        self.assertIn("// java.util.Set", formatted)
        self.assertEqual(formatted, normalize(formatted, {}))

    def test_conflicting_types(self):
        source = """package example;

import java.awt.List;

class Example {
    java.util.List<String> values;
    List other;
}
"""
        self.assertEqual(source, normalize(source, {}))


if __name__ == "__main__":
    unittest.main()
