package unlegit.focus.tools;

import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SupportedAnnotationTypes(EventLinkProcessor.EVENT_LINK)
@SupportedOptions(EventLinkProcessor.REGISTRY)
public final class EventLinkProcessor extends AbstractProcessor {
    static final String EVENT_LINK = "unlegit.focus.core.events.annotations.EventLink";
    static final String REGISTRY = "unlegit.focus.eventlinks";
    private static final String EVENT = "unlegit.focus.core.events.interfaces.Event";
    private static final String PACKAGE = "unlegit.focus.core.events";
    private static final String NAME = "GeneratedEventLinks";
    private static final String FIELD = "\t";
    private static final Pattern OWNER = Pattern.compile("^\\s*LINKS\\.put\\(([\\w.$]+)\\.class, object -> \\{$");
    private static final Pattern LINK = Pattern.compile(
            "^\\s*new EventBus\\.Link\\(([\\w.$]+)\\.class, \\(byte\\) (-?\\d+), event -> ([\\w.$]+)\\.(\\w+)\\(\\(\\1\\) event\\), \"\\4\"\\),$");

    private boolean written;

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        TypeElement eventLink = processingEnv.getElementUtils().getTypeElement(EVENT_LINK);
        TypeElement event = processingEnv.getElementUtils().getTypeElement(EVENT);
        if (written || eventLink == null || event == null) return false;

        TypeMirror eventType = processingEnv.getTypeUtils().erasure(event.asType());
        Map<String, Link> current = new LinkedHashMap<>();
        Map<String, TypeElement> origins = new LinkedHashMap<>();
        boolean failed = false;

        for (Element element : round.getElementsAnnotatedWith(eventLink)) {
            if (element.getKind() != ElementKind.METHOD) continue;
            ExecutableElement method = (ExecutableElement) element;
            TypeElement owner = (TypeElement) method.getEnclosingElement();
            origins.putIfAbsent(owner.getQualifiedName().toString(), owner);

            if (!method.getModifiers().contains(Modifier.PUBLIC) || !isReachable(owner)) {
                failed = error(method, "@EventLink methods and their classes have to be public, the generated event table calls them directly");
            } else if (method.getParameters().size() != 1 || !processingEnv.getTypeUtils().isAssignable(param(method), eventType)) {
                failed = error(method, "@EventLink methods take exactly one Event parameter");
            } else {
                Link link = link(owner, method);
                current.put(link.key(), link);
            }
        }

        if (failed) return false;

        List<Link> previous = read();
        Map<String, Link> links = new LinkedHashMap<>(current);

        for (Link old : previous) {
            if (origins.containsKey(old.owner()) || links.containsKey(old.key())) continue;
            Link valid = validate(old);
            if (valid != null) links.put(valid.key(), valid);
        }

        if (links.isEmpty() && previous.isEmpty() && containsLinks(generatedSource())) {
            written = true;
            return false;
        }

        if (!write(links.values(), origins)) return false;

        save(links.values());
        written = true;
        return false;
    }

    private Link link(TypeElement owner, ExecutableElement method) {
        return new Link(owner.getQualifiedName().toString(), method.getSimpleName().toString(),
                param(method).toString(), priority(method), method.getModifiers().contains(Modifier.STATIC));
    }

    private Link validate(Link old) {
        TypeElement type = processingEnv.getElementUtils().getTypeElement(old.owner());
        if (type == null || !isReachable(type)) return null;

        for (Element element : type.getEnclosedElements()) {
            if (element.getKind() != ElementKind.METHOD) continue;
            ExecutableElement method = (ExecutableElement) element;

            if (!method.getSimpleName().contentEquals(old.method())) continue;
            if (!method.getModifiers().contains(Modifier.PUBLIC)) continue;
            if (method.getParameters().size() != 1) continue;
            if (!param(method).toString().equals(old.param())) continue;
            if (!annotated(method)) continue;

            return link(type, method);
        }

        return null;
    }

    private boolean annotated(ExecutableElement method) {
        for (AnnotationMirror mirror : method.getAnnotationMirrors()) {
            if (mirror.getAnnotationType().toString().equals(EVENT_LINK)) return true;
        }
        return false;
    }

    private List<Link> read() {
        List<Link> links = readRegistry();
        if (!links.isEmpty()) return links;
        return parse(generatedSource());
    }

    private List<Link> readRegistry() {
        Path path = registryPath();
        if (path == null || !Files.isRegularFile(path)) return List.of();

        List<Link> links = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                String[] parts = line.split(FIELD, -1);
                if (parts.length < 4) continue;

                try {
                    links.add(new Link(parts[0], parts[1], parts[2], Integer.parseInt(parts[3]), false));
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        return links;
    }

    private List<Link> parse(String source) {
        if (source == null) return List.of();

        List<Link> links = new ArrayList<>();
        String owner = null;

        for (String line : source.split("\\R")) {
            Matcher ownerMatcher = OWNER.matcher(line);
            if (ownerMatcher.matches()) {
                owner = ownerMatcher.group(1);
                continue;
            }
            if (owner == null) continue;

            Matcher matcher = LINK.matcher(line);
            if (!matcher.matches()) continue;

            links.add(new Link(owner, matcher.group(4), matcher.group(1), Integer.parseInt(matcher.group(2)),
                    !matcher.group(3).equals("owner")));
        }

        return links;
    }

    private String generatedSource() {
        try {
            FileObject file = processingEnv.getFiler().getResource(StandardLocation.SOURCE_OUTPUT, PACKAGE, NAME + ".java");
            StringBuilder source = new StringBuilder();

            try (Reader reader = file.openReader(true)) {
                char[] buffer = new char[8192];
                int read;
                while ((read = reader.read(buffer)) != -1) source.append(buffer, 0, read);
            }

            return source.toString();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean containsLinks(String source) {
        return source != null && source.contains("LINKS.put(");
    }

    private void save(Collection<Link> links) {
        Path path = registryPath();
        if (path == null) return;

        StringBuilder out = new StringBuilder();
        for (Link link : links) {
            out.append(link.owner()).append(FIELD).append(link.method()).append(FIELD)
                    .append(link.param()).append(FIELD).append(link.priority()).append('\n');
        }

        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
            Files.write(path, out.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.NOTE, "Couldn't write the event link registry: " + e);
        }
    }

    private Path registryPath() {
        String value = processingEnv.getOptions().get(REGISTRY);
        if (value == null || value.isBlank()) return null;

        try {
            return Paths.get(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private boolean write(Collection<Link> links, Map<String, TypeElement> origins) {
        StringBuilder out = new StringBuilder("package " + PACKAGE + ";\n\n"
                + "import java.util.IdentityHashMap;\nimport java.util.Map;\nimport java.util.function.Function;\n\n"
                + "@SuppressWarnings({\"rawtypes\", \"unchecked\"})\n"
                + "final class " + NAME + " {\n"
                + "    private static final Map<Class<?>, Function<Object, EventBus.Link[]>> LINKS = new IdentityHashMap<>();\n\n"
                + "    static {\n");

        String owner = null;
        for (Link link : links) {
            if (!link.owner().equals(owner)) {
                if (owner != null) out.append("            };\n        });\n");

                out.append(String.format("        LINKS.put(%1$s.class, object -> {\n"
                        + "            %1$s owner = (%1$s) object;\n"
                        + "            return new EventBus.Link[] {\n", link.owner()));
                owner = link.owner();
            }

            out.append(String.format("                new EventBus.Link(%1$s.class, (byte) %2$d, event -> %3$s.%4$s((%1$s) event), \"%4$s\"),\n",
                    link.param(), link.priority(), link.isStatic() ? link.owner() : "owner", link.method()));
        }

        if (owner != null) out.append("            };\n        });\n");

        out.append("    }\n\n"
                + "    private " + NAME + "() {\n    }\n\n"
                + "    static EventBus.Link[] of(Object obj) {\n"
                + "        Function<Object, EventBus.Link[]> links = LINKS.get(obj.getClass());\n"
                + "        return links == null ? null : links.apply(obj);\n"
                + "    }\n}\n");

        try (Writer writer = processingEnv.getFiler().createSourceFile(PACKAGE + "." + NAME,
                origins.values().toArray(new Element[0])).openWriter()) {
            writer.write(out.toString());
            return true;
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "Couldn't write " + NAME + ": " + e);
            return false;
        }
    }

    private int priority(ExecutableElement method) {
        for (AnnotationMirror mirror : method.getAnnotationMirrors()) {
            if (!mirror.getAnnotationType().toString().equals(EVENT_LINK)) continue;

            for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> value
                    : processingEnv.getElementUtils().getElementValuesWithDefaults(mirror).entrySet()) {
                if (value.getKey().getSimpleName().contentEquals("value")) {
                    return ((Number) value.getValue().getValue()).intValue();
                }
            }
        }
        throw new IllegalStateException("No @EventLink on " + method);
    }

    private static boolean isReachable(TypeElement type) {
        for (Element current = type; current instanceof TypeElement; current = current.getEnclosingElement()) {
            if (!current.getModifiers().contains(Modifier.PUBLIC)) return false;
        }
        return true;
    }

    private TypeMirror param(ExecutableElement method) {
        return processingEnv.getTypeUtils().erasure(method.getParameters().get(0).asType());
    }

    private boolean error(Element element, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
        return true;
    }

    private record Link(String owner, String method, String param, int priority, boolean isStatic) {
        String key() {
            return owner + '#' + method + '#' + param;
        }
    }
}
