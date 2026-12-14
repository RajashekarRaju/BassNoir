import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles;
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment;
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.kotlin.config.CompilerConfiguration;
import org.jetbrains.kotlin.kdoc.psi.impl.KDocName;
import org.jetbrains.kotlin.lexer.KotlinLexer;
import org.jetbrains.kotlin.lexer.KtTokens;
import org.jetbrains.kotlin.psi.*;

// Check project conventions ktlint cannot express. The parser comes from the pinned ktlint CLI.
class KotlinStyle {
    private static final Pattern TYPE_REFERENCE = Pattern.compile(
        "(?<![\\w.])(?:android|androidx|java|javax|kotlin|kotlinx|org|com|groovy)(?:\\s*\\.\\s*[a-z][\\w]*)*\\s*\\.\\s*[A-Z][\\w]*"
    );
    private static final Pattern DIRECTIVE = Pattern.compile("(?m)^(?:package|import) [^\\n]+");
    private static final Pattern LEADING_SPACE = Pattern.compile("^\\s*");
    private static final Pattern TRAILING_SPACE = Pattern.compile("\\s*$");
    private static final Set<String> COMPOSE_DIMENSION_FUNCTIONS = Set.of(
        "androidx.compose.foundation.layout.height",
        "androidx.compose.foundation.layout.size",
        "androidx.compose.foundation.layout.width"
    );

    record Source(Path path, KtFile syntax) {}
    record Edit(int start, int end, String text, String message) {}
    record Signature(List<KtParameter> parameters) {}

    public static void main(String[] args) throws Exception {
        boolean fix = List.of(args).contains("--fix");
        var lifetime = Disposer.newDisposable();
        try {
            var environment = KotlinCoreEnvironment.createForProduction(
                lifetime, new CompilerConfiguration(), EnvironmentConfigFiles.JVM_CONFIG_FILES
            );
            var factory = new KtPsiFactory(environment.getProject(), false);
            verifyRewriteFixtures(factory);
            verifyDimensionImportFixture(factory);
            var sources = new ArrayList<Source>();
            for (String root : List.of("app", "core", "feature", "session-fixture", "implementation", "test-support")) {
                try (var paths = Files.walk(Path.of(root))) {
                    for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) {
                        String name = path.toString().replace('\\', '/');
                        if (name.contains("/build/") || name.contains("/.gradle/")) continue;
                        if (name.endsWith(".kt") || name.endsWith("/build.gradle.kts")) {
                            sources.add(new Source(path, factory.createFile(path.getFileName().toString(), Files.readString(path))));
                        }
                    }
                }
            }
            for (Path path : List.of(Path.of("build.gradle.kts"), Path.of("settings.gradle.kts"))) {
                sources.add(new Source(path, factory.createFile(path.toString(), Files.readString(path))));
            }

            Map<String, List<Signature>> signatures = new HashMap<>();
            Set<String> packages = new HashSet<>();
            for (Source source : sources) {
                String pkg = source.syntax().getPackageFqName().asString();
                if (!pkg.isEmpty()) packages.add(pkg);
                for (KtClass type : PsiTreeUtil.findChildrenOfType(source.syntax(), KtClass.class)) {
                    if (type.isInterface() || type.getFqName() == null || type instanceof KtEnumEntry) continue;
                    var constructors = signatures.computeIfAbsent(type.getFqName().asString(), ignored -> new ArrayList<>());
                    constructors.add(new Signature(type.getPrimaryConstructorParameters()));
                    for (var constructor : type.getSecondaryConstructors()) {
                        constructors.add(new Signature(constructor.getValueParameters()));
                    }
                }
                for (KtDeclaration declaration : source.syntax().getDeclarations()) {
                    if (declaration instanceof KtNamedFunction function && function.getName() != null
                        && function.getReceiverTypeReference() == null) {
                        signatures.computeIfAbsent(pkg + "." + function.getName(), ignored -> new ArrayList<>())
                            .add(new Signature(function.getValueParameters()));
                    }
                }
            }

            int findings = 0;
            for (Source source : sources) {
                String before = source.syntax().getText();
                List<Edit> edits = edits(source, signatures, packages);
                if (edits.isEmpty()) continue;
                findings += edits.size();
                if (fix) {
                    Files.writeString(source.path(), applyEdits(before, edits));
                } else {
                    for (Edit edit : edits) {
                        long line = before.substring(0, edit.start()).chars().filter(c -> c == '\n').count() + 1;
                        System.err.println(source.path() + ":" + line + ": " + edit.message());
                    }
                }
            }
            if (findings > 0 && !fix) System.exit(1);
            System.out.println(fix ? "Applied " + findings + " Kotlin style edits." : "Kotlin project style passed.");
        } finally {
            Disposer.dispose(lifetime);
        }
    }

    private static String applyEdits(String before, List<Edit> edits) {
        var after = new StringBuilder(before);
        edits.sort(Comparator.comparingInt(Edit::start).thenComparingInt(Edit::end).reversed());
        int previousStart = before.length() + 1;
        for (Edit edit : edits) {
            if (edit.end() > previousStart) continue;
            after.replace(edit.start(), edit.end(), edit.text());
            previousStart = edit.start();
        }
        return after.toString();
    }

    private static void verifyRewriteFixtures(KtPsiFactory factory) {
        String before = """
            package fixture

            fun example() {
                fun abs(
                    value: Int,
                ): Int {
                    return value
                }

                val absolute = kotlin.math.abs(-5)
                val values = kotlin.collections.listOf(absolute)
                val reader: Reader = Reader()
                if (run {
                    val valid = values.isNotEmpty()
                    valid
                }) {
                    reader.read("ready")
                }
                if (values
                    .isNotEmpty()
                ) {
                    println(absolute)
                }
                if (absolute ==
                    5
                ) {
                    println(absolute)
                }
            }

            class Reader {

                fun read(
                    stage: String,
                ) {
                    println(stage)
                }
            }
            """;
        var source = new Source(Path.of("StyleFixture.kt"), factory.createFile("StyleFixture.kt", before));
        var changes = edits(source, Map.of(), Set.of("fixture"));
        String after = applyEdits(before, changes);
        if (!after.contains("import kotlin.math.abs as ImportedAbs\n")
            || !after.contains("val absolute = ImportedAbs(-5)")
            || !after.contains("import kotlin.collections.listOf\n")
            || !after.contains("val values = listOf(absolute)")
            || !after.contains("reader.read(stage = \"ready\")")
            || !after.contains("val valid = values.isNotEmpty()\n        valid")
            || !after.contains("if (values\n        .isNotEmpty()\n")
            || !after.contains("if (absolute == 5) {")) {
            throw new IllegalStateException("Unexpected Kotlin style rewrite:\n" + after);
        }
    }

    private static List<Edit> edits(Source source, Map<String, List<Signature>> signatures, Set<String> packages) {
        KtFile file = source.syntax();
        String text = file.getText();
        List<Edit> edits = new ArrayList<>();
        Map<String, String> imports = new HashMap<>();
        for (KtImportDirective directive : file.getImportDirectives()) {
            if (directive.getImportedFqName() == null) continue;
            var name = directive.getImportedFqName();
            imports.put(directive.getAliasName() == null ? name.shortName().asString() : directive.getAliasName(), name.asString());
        }

        var packageDirective = file.getPackageDirective();
        if (packageDirective != null && !packageDirective.getText().isBlank() && !file.getImportDirectives().isEmpty()) {
            int from = end(packageDirective);
            int to = start(file.getImportDirectives().getFirst());
            String gap = text.substring(from, to);
            if (gap.isBlank() && !gap.equals("\n\n")) {
                edits.add(new Edit(from, to, "\n\n", "Leave one blank line between the package and imports."));
            } else if (!gap.isBlank() && !gap.matches("(?s).*\\n[ \\t]*\\n.*")) {
                String breakBeforeImport = gap.contains("\n") ? "\n" : "\n\n";
                edits.add(new Edit(to, to, breakBeforeImport, "Separate the package section from the imports."));
            }
        }
        qualifiedImports(file, text, imports, packages, edits);
        unusedDimensionImports(file, edits);
        for (KtClassBody body : PsiTreeUtil.findChildrenOfType(file, KtClassBody.class)) {
            if (body.getLBrace() == null || body.getRBrace() == null) continue;
            int open = end(body.getLBrace());
            String interior = text.substring(open, start(body.getRBrace()));
            if (interior.isBlank()) continue;
            var gap = LEADING_SPACE.matcher(interior);
            gap.find();
            var owner = body.getParent();
            boolean compact = (owner instanceof KtClass type
                && (type.isEnum() || type.isInterface() || type.hasModifier(KtTokens.SEALED_KEYWORD)))
                || (owner instanceof KtObjectDeclaration object && object.isCompanion());
            int expectedNewlines = compact ? 1 : 2;
            if (gap.group().chars().filter(c -> c == '\n').count() != expectedNewlines) {
                String message = compact
                    ? "Start sealed classes, enum classes, interfaces and companion objects without an opening blank line."
                    : "Leave one blank line after the type opens.";
                edits.add(new Edit(open, open + gap.end(), "\n".repeat(expectedNewlines), message));
            }
        }
        for (KtParameterList list : PsiTreeUtil.findChildrenOfType(file, KtParameterList.class)) {
            if (list.getParent() instanceof KtFunctionType || list.getParent() instanceof KtCatchClause) continue;
            wrapList(text, list.getLeftParenthesis(), list.getRightParenthesis(), list.getParameters(), edits);
        }
        for (KtValueArgumentList list : PsiTreeUtil.findChildrenOfType(file, KtValueArgumentList.class)) {
            if (list.getText().contains("\n")) {
                wrapList(text, list.getLeftParenthesis(), list.getRightParenthesis(), list.getArguments(), edits);
            }
            if (list.getParent() instanceof KtCallExpression call) {
                nameArguments(file, call, imports, signatures, edits);
            }
        }
        for (KtProperty property : PsiTreeUtil.findChildrenOfType(file, KtProperty.class)) {
            keepValueWithEquals(text, property.getEqualsToken(), property.getInitializer(), edits);
        }
        for (KtValueArgument argument : PsiTreeUtil.findChildrenOfType(file, KtValueArgument.class)) {
            keepValueWithEquals(text, argument.getEqualsToken(), argument.getArgumentExpression(), edits);
        }
        for (KtBinaryExpression expression : PsiTreeUtil.findChildrenOfType(file, KtBinaryExpression.class)) {
            if (KtTokens.ALL_ASSIGNMENTS.contains(expression.getOperationToken())) {
                keepValueWithEquals(text, expression.getOperationReference(), expression.getRight(), edits);
            }
        }
        for (KtFunctionLiteral lambda : PsiTreeUtil.findChildrenOfType(file, KtFunctionLiteral.class)) {
            var left = lambda.getLBrace();
            var right = lambda.getRBrace();
            if (left == null || right == null) continue;
            int from = end(left);
            int to = start(right);
            if (from < to && text.substring(from, to).isBlank()) {
                edits.add(new Edit(from, to, "", "Write empty lambdas as {}."));
            }
        }
        for (KtIfExpression expression : PsiTreeUtil.findChildrenOfType(file, KtIfExpression.class)) {
            var left = expression.getLeftParenthesis();
            var right = expression.getRightParenthesis();
            if (left == null || right == null) continue;
            int from = end(left);
            int to = start(right);
            String condition = text.substring(from, to);
            if (!condition.contains("\n")) continue;
            var conditionNode = expression.getCondition();
            if (conditionNode == null
                || PsiTreeUtil.findChildOfType(conditionNode, KtBlockExpression.class) != null
                || PsiTreeUtil.findChildrenOfType(conditionNode, KtValueArgumentList.class).stream()
                    .anyMatch(list -> list.getText().contains("\n"))
                || (conditionNode instanceof KtQualifiedExpression && PsiTreeUtil.findChildOfType(conditionNode, KtCallExpression.class) != null)) {
                continue;
            }
            String inline = inlineCondition(condition);
            if (inline == null) continue;
            int lineStart = text.lastIndexOf('\n', from - 1) + 1;
            int lineEnd = text.indexOf('\n', to);
            if (lineEnd < 0) lineEnd = text.length();
            if (from - lineStart + inline.length() + lineEnd - to <= 120) {
                edits.add(new Edit(from, to, inline, "Keep short if conditions on one line."));
            }
        }
        for (KtNamedFunction function : PsiTreeUtil.findChildrenOfType(file, KtNamedFunction.class)) {
            var equals = function.getEqualsToken();
            var type = function.getTypeReference();
            var body = function.getBodyExpression();
            if (equals == null || body == null) continue;
            if (type == null) {
                edits.add(new Edit(start(equals), end(equals), equals.getText(), "Use a block body and declare the return type if it is not Unit."));
                continue;
            }
            String prefix = Set.of("Unit", "kotlin.Unit").contains(type.getText()) ? "" : "return ";
            edits.add(new Edit(start(equals), start(body), "{\n" + prefix, "Use a block body for functions with explicit return types."));
            edits.add(new Edit(end(body), end(body), "\n}", "Close the function block body."));
        }
        return edits;
    }

    private static void verifyDimensionImportFixture(KtPsiFactory factory) {
        String before = """
            package fixture

            import androidx.compose.foundation.layout.height as fixedHeight
            import androidx.compose.foundation.layout.size
            import androidx.compose.foundation.layout.width

            fun fixture() {
                println(bounds.width)
                draw(width = 24)
                Modifier.fixedHeight(24.dp)
                val resize = Modifier::size
            }
            """;
        KtFile file = factory.createFile("DimensionImports.kt", before);
        var edits = new ArrayList<Edit>();
        unusedDimensionImports(file, edits);
        if (edits.size() != 1 || !applyEdits(before, edits)
            .equals(before.replace("import androidx.compose.foundation.layout.width\n", ""))) {
            throw new IllegalStateException("A property read or named argument must not keep an unused Compose size import.");
        }
    }

    private static void unusedDimensionImports(KtFile file, List<Edit> edits) {
        var imports = file.getImportDirectives().stream()
            .filter(directive -> directive.getImportedFqName() != null
                && COMPOSE_DIMENSION_FUNCTIONS.contains(directive.getImportedFqName().asString()))
            .toList();
        if (imports.isEmpty()) return;

        // These imports are functions. A like-named property or named argument cannot use them.
        Set<String> uses = new HashSet<>();
        for (KtCallExpression call : PsiTreeUtil.findChildrenOfType(file, KtCallExpression.class)) {
            if (call.getCalleeExpression() instanceof KtNameReferenceExpression reference) {
                uses.add(reference.getReferencedName());
            }
        }
        for (KtCallableReferenceExpression reference : PsiTreeUtil.findChildrenOfType(file, KtCallableReferenceExpression.class)) {
            uses.add(reference.getCallableReference().getReferencedName());
        }
        for (KDocName link : PsiTreeUtil.findChildrenOfType(file, KDocName.class)) {
            uses.add(link.getNameText());
        }

        String text = file.getText();
        for (KtImportDirective directive : imports) {
            String name = directive.getAliasName() == null
                ? directive.getImportedFqName().shortName().asString() : directive.getAliasName();
            if (uses.contains(name)) continue;
            int from = start(directive);
            int to = end(directive);
            if (to < text.length() && text.charAt(to) == '\n') to++;
            edits.add(new Edit(from, to, "", "Remove unused import " + directive.getImportedFqName() + "."));
        }
    }

    private static String inlineCondition(String condition) {
        var lexer = new KotlinLexer();
        lexer.start(condition);
        var result = new StringBuilder();
        while (lexer.getTokenType() != null) {
            String token = lexer.getTokenType().toString();
            String value = condition.substring(lexer.getTokenStart(), lexer.getTokenEnd());
            if (token.contains("COMMENT") || token.equals("KDOC")) return null;
            if (value.contains("\n")) {
                if (!token.equals("WHITE_SPACE")) return null;
                value = " ";
            }
            result.append(value);
            lexer.advance();
        }
        return result.toString().strip();
    }

    private static void keepValueWithEquals(String text, PsiElement equals, KtExpression value, List<Edit> edits) {
        if (equals == null || value == null) return;
        int from = end(equals);
        int to = start(value);
        if (!text.substring(from, to).matches("[ \\t]*\\n[ \\t\\n]*")) return;
        int valueLineEnd = text.indexOf('\n', to);
        if (valueLineEnd < 0) valueLineEnd = text.length();
        int prefixLength = from - text.lastIndexOf('\n', from - 1) - 1;
        if (prefixLength + 1 + valueLineEnd - to <= 120) {
            edits.add(new Edit(from, to, " ", "Start the value on the line with the assignment operator when it fits."));
        }
    }

    private static void wrapList(String text, PsiElement left, PsiElement right, List<? extends PsiElement> items, List<Edit> edits) {
        if (left == null || right == null || items.isEmpty()) return;
        int previous = end(left);
        for (PsiElement item : items) {
            lineBreak(text, previous, start(item), edits);
            previous = end(item);
        }
        lineBreak(text, previous, start(right), edits);
    }

    private static void lineBreak(String text, int from, int to, List<Edit> edits) {
        String gap = text.substring(from, to);
        if (gap.indexOf('\n') >= 0) return;
        var trailing = TRAILING_SPACE.matcher(gap);
        trailing.find();
        edits.add(new Edit(from + trailing.start(), to, "\n", "Start each parameter or argument and the closing parenthesis on its own line."));
    }

    private static void nameArguments(KtFile file, KtCallExpression call, Map<String, String> imports,
                                      Map<String, List<Signature>> signatures, List<Edit> edits) {
        if (!(call.getCalleeExpression() instanceof KtNameReferenceExpression reference)) return;
        String name = reference.getReferencedName();
        String target = imports.getOrDefault(name, file.getPackageFqName().asString() + "." + name);
        List<Signature> available;
        if (call.getParent() instanceof KtDotQualifiedExpression qualified && qualified.getSelectorExpression() == call) {
            String receiver = qualified.getReceiverExpression().getText();
            if (receiver.matches("[A-Z][\\w]*")) {
                target = imports.getOrDefault(receiver, file.getPackageFqName().asString() + "." + receiver) + "." + name;
                available = signatures.getOrDefault(target, List.of());
            } else if (qualified.getReceiverExpression() instanceof KtNameReferenceExpression) {
                available = localReceiverSignatures(file, call, receiver, name, imports);
            } else {
                return;
            }
        } else if (call.getParent() instanceof KtSafeQualifiedExpression) {
            return;
        } else {
            KtClassOrObject owner = PsiTreeUtil.getParentOfType(call, KtClassOrObject.class);
            var members = owner == null ? List.<Signature>of() : owner.getDeclarations().stream()
                .filter(KtNamedFunction.class::isInstance)
                .map(KtNamedFunction.class::cast)
                .filter(function -> name.equals(function.getName()) && function.getReceiverTypeReference() == null)
                .map(function -> new Signature(function.getValueParameters()))
                .toList();
            available = members.isEmpty() ? signatures.getOrDefault(target, List.of()) : members;
        }
        List<KtValueArgument> arguments = call.getValueArgumentList().getArguments();
        if (arguments.isEmpty() || available.isEmpty()) return;
        int argumentCount = arguments.size() + call.getLambdaArguments().size();
        // This is intentionally restricted to direct repository calls. Leave overloaded calls with
        // competing names, indirect calls, Java APIs and varargs to Kotlin and code review.
        List<Signature> candidates = available.stream()
            .filter(signature -> signature.parameters().stream().noneMatch(KtParameter::isVarArg))
            .filter(signature -> signature.parameters().size() >= argumentCount)
            .filter(signature -> signature.parameters().stream().filter(p -> !p.hasDefaultValue()).count() <= argumentCount)
            .filter(signature -> arguments.stream().allMatch(arg -> !arg.isNamed()
                || signature.parameters().stream().anyMatch(p -> p.getName().equals(arg.getArgumentName().getAsName().asString()))))
            .toList();
        if (candidates.isEmpty()) return;
        for (int i = 0; i < arguments.size(); i++) {
            if (arguments.get(i).isNamed()) continue;
            int index = i;
            Set<String> names = new HashSet<>();
            candidates.forEach(signature -> names.add(signature.parameters().get(index).getName()));
            if (names.size() == 1 && names.iterator().next() != null) {
                int offset = start(arguments.get(i));
                edits.add(new Edit(offset, offset, names.iterator().next() + " = ", "Name the argument to " + name + "."));
            }
        }
    }

    private static List<Signature> localReceiverSignatures(KtFile file, KtCallExpression call, String receiver,
                                                          String method, Map<String, String> imports) {
        KtProperty local = null;
        for (PsiElement scope = call.getParent(); scope != null; scope = scope.getParent()) {
            if (scope instanceof KtDeclarationWithBody || scope instanceof KtClassBody) break;
            if (!(scope instanceof KtBlockExpression block)) continue;
            var candidates = block.getStatements().stream()
                .filter(KtProperty.class::isInstance)
                .map(KtProperty.class::cast)
                .filter(property -> receiver.equals(property.getName()) && end(property) <= start(call))
                .toList();
            if (!candidates.isEmpty()) {
                if (candidates.size() != 1) return List.of();
                local = candidates.getFirst();
                break;
            }
        }
        if (local == null || local.isVar() || local.getTypeReference() == null) return List.of();
        String typeName = local.getTypeReference().getText();
        if (imports.containsKey(typeName)) return List.of();
        var matchingTypes = PsiTreeUtil.findChildrenOfType(file, KtClass.class).stream()
            .filter(type -> typeName.equals(type.getName()))
            .toList();
        if (matchingTypes.size() != 1) return List.of();
        var type = matchingTypes.getFirst();
        if (!file.getDeclarations().contains(type) || type.isInterface() || !type.getSuperTypeListEntries().isEmpty()
            || type.hasModifier(KtTokens.OPEN_KEYWORD) || type.hasModifier(KtTokens.ABSTRACT_KEYWORD)
            || type.hasModifier(KtTokens.SEALED_KEYWORD)) return List.of();
        var methods = type.getDeclarations().stream()
            .filter(KtNamedFunction.class::isInstance)
            .map(KtNamedFunction.class::cast)
            .filter(function -> method.equals(function.getName()) && function.getReceiverTypeReference() == null)
            .map(function -> new Signature(function.getValueParameters()))
            .toList();
        return methods.size() == 1 ? methods : List.of();
    }

    private static void qualifiedImports(KtFile file, String text, Map<String, String> imports, Set<String> packages, List<Edit> edits) {
        var masked = new StringBuilder(text);
        var lexer = new KotlinLexer();
        lexer.start(text);
        while (lexer.getTokenType() != null) {
            String token = lexer.getTokenType().toString();
            if (token.contains("COMMENT") || token.equals("KDOC") || token.equals("REGULAR_STRING_PART")
                || token.equals("CHARACTER_LITERAL") || token.equals("ESCAPE_SEQUENCE")) {
                mask(masked, lexer.getTokenStart(), lexer.getTokenEnd());
            }
            lexer.advance();
        }
        var directives = DIRECTIVE.matcher(text);
        while (directives.find()) mask(masked, directives.start(), directives.end());

        var qualified = new ArrayList<int[]>();
        var types = TYPE_REFERENCE.matcher(masked);
        while (types.find()) qualified.add(new int[] {types.start(), types.end()});
        var knownPackages = new HashSet<>(packages);
        imports.values().forEach(name -> knownPackages.add(name.substring(0, name.lastIndexOf('.'))));
        knownPackages.addAll(List.of("kotlin.collections", "kotlin.math", "kotlin.text", "kotlin.sequences",
            "kotlinx.coroutines", "kotlinx.coroutines.flow", "androidx.compose.runtime", "org.koin.core.parameter"));
        for (String pkg : knownPackages) {
            String qualifier = Pattern.quote(pkg).replace(".", "\\E\\s*\\.\\s*\\Q");
            var functions = Pattern.compile("(?<![\\w.])" + qualifier + "\\s*\\.\\s*[a-z][\\w]*(?=\\s*\\()").matcher(masked);
            while (functions.find()) qualified.add(new int[] {functions.start(), functions.end()});
        }
        qualified.sort(Comparator.comparingInt(position -> position[0]));
        var added = new TreeSet<String>();
        Map<String, String> spellings = new HashMap<>(imports);
        Set<String> declared = new HashSet<>();
        for (KtDeclaration declaration : file.getDeclarations()) {
            if (declaration instanceof KtNamedDeclaration named) declared.add(named.getName());
        }
        var nestedNames = new HashSet<String>();
        for (KtNamedDeclaration declaration : PsiTreeUtil.findChildrenOfType(file, KtNamedDeclaration.class)) {
            if (declaration.getParent() != file) nestedNames.add(declaration.getName());
        }
        for (int[] position : qualified) {
            String name = text.substring(position[0], position[1]).replaceAll("\\s+", "");
            if (!name.matches("[\\w.]+")) continue;
            String shortName = name.substring(name.lastIndexOf('.') + 1);
            String existing = spellings.entrySet().stream().filter(entry -> entry.getValue().equals(name))
                .map(Map.Entry::getKey).filter(spelling -> !nestedNames.contains(spelling)).sorted().findFirst().orElse(null);
            if (existing == null) {
                existing = name.equals("android.R") ? "AndroidR" : shortName;
                boolean samePackage = name.startsWith(file.getPackageFqName().asString() + ".")
                    && name.lastIndexOf('.') == file.getPackageFqName().asString().length();
                if (spellings.containsKey(existing) || nestedNames.contains(existing) || (!samePackage && declared.contains(existing))) {
                    existing = "Imported" + Character.toUpperCase(shortName.charAt(0)) + shortName.substring(1);
                    while (spellings.containsKey(existing) || declared.contains(existing) || nestedNames.contains(existing)) existing += "Alias";
                }
                spellings.put(existing, name);
                if (!samePackage || !existing.equals(shortName)) {
                    added.add(name + (existing.equals(shortName) ? "" : " as " + existing));
                }
            }
            edits.add(new Edit(position[0], position[1], existing, "Import " + name + " at the top of the file."));
        }
        if (!added.isEmpty()) {
            if (!file.getImportDirectives().isEmpty()) {
                int at = end(file.getImportDirectives().getLast());
                edits.add(new Edit(at, at, "\nimport " + String.join("\nimport ", added), "Add explicit imports."));
            } else if (file.getPackageDirective() != null && !file.getPackageDirective().getText().isEmpty()) {
                int at = end(file.getPackageDirective());
                edits.add(new Edit(at, at, "\n\nimport " + String.join("\nimport ", added), "Add explicit imports."));
            } else {
                edits.add(new Edit(0, 0, "import " + String.join("\nimport ", added) + "\n\n", "Add explicit imports."));
            }
        }
    }

    private static void mask(StringBuilder text, int start, int end) {
        for (int i = start; i < end; i++) {
            if (text.charAt(i) != '\n') text.setCharAt(i, ' ');
        }
    }

    private static int start(PsiElement element) { return element.getTextRange().getStartOffset(); }
    private static int end(PsiElement element) { return element.getTextRange().getEndOffset(); }
}
