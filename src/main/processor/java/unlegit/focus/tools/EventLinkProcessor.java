import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import java.io.IOException;
import java.io.Writer;
import java.util.*;

@SupportedAnnotationTypes(EventLinkProcessor.EVENT_LINK)
public final class EventLinkProcessor extends AbstractProcessor {
    static final String EVENT_LINK = "unlegit.focus.core.events.annotations.EventLink";
    private static final String EVENT = "unlegit.focus.core.events.interfaces.Event";
    private static final String PACKAGE = "unlegit.focus.core.events";
    private static final String NAME = "GeneratedEventLinks";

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
        Map<TypeElement, List<ExecutableElement>> handlers = new LinkedHashMap<>();
        boolean failed = false;

        for (Element element : round.getElementsAnnotatedWith(eventLink)) {
            if (element.getKind() != ElementKind.METHOD) continue;
            ExecutableElement method = (ExecutableElement) element;
            TypeElement owner = (TypeElement) method.getEnclosingElement();

            if (!method.getModifiers().contains(Modifier.PUBLIC) || !isReachable(owner)) {
                failed = error(method, "@EventLink methods and their classes have to be public, the generated event table calls them directly");
            } else if (method.getParameters().size() != 1 || !processingEnv.getTypeUtils().isAssignable(param(method), eventType)) {
                failed = error(method, "@EventLink methods take exactly one Event parameter");
            } else {
                handlers.computeIfAbsent(owner, key -> new ArrayList<>()).add(method);
            }
        }

        if (!failed) {
            write(handlers);
            written = true;
        }
        return false;
    }

    private void write(Map<TypeElement, List<ExecutableElement>> handlers) {
        StringBuilder out = new StringBuilder("package " + PACKAGE + ";\n\n"
                + "import java.util.IdentityHashMap;\nimport java.util.Map;\nimport java.util.function.Function;\n\n"
                + "@SuppressWarnings({\"rawtypes\", \"unchecked\"})\n"
                + "final class " + NAME + " {\n"
                + "    private static final Map<Class<?>, Function<Object, EventBus.Link[]>> LINKS = new IdentityHashMap<>();\n\n"
                + "    static {\n");

        handlers.forEach((type, methods) -> {
            String owner = type.getQualifiedName().toString();
            out.append(String.format("        LINKS.put(%1$s.class, object -> {\n"
                    + "            %1$s owner = (%1$s) object;\n"
                    + "            return new EventBus.Link[] {\n", owner));

            for (ExecutableElement method : methods) {
                String target = method.getModifiers().contains(Modifier.STATIC) ? owner : "owner";
                out.append(String.format("                new EventBus.Link(%1$s.class, %2$s, event -> %3$s.%4$s((%1$s) event), \"%4$s\"),\n",
                        param(method), priority(method), target, method.getSimpleName()));
            }

            out.append("            };\n        });\n");
        });

        out.append("    }\n\n"
                + "    private " + NAME + "() {\n    }\n\n"
                + "    static EventBus.Link[] of(Object obj) {\n"
                + "        Function<Object, EventBus.Link[]> links = LINKS.get(obj.getClass());\n"
                + "        return links == null ? null : links.apply(obj);\n"
                + "    }\n}\n");

        try (Writer writer = processingEnv.getFiler().createSourceFile(PACKAGE + "." + NAME,
                handlers.keySet().toArray(new Element[0])).openWriter()) {
            writer.write(out.toString());
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "Couldn't write " + NAME + ": " + e);
        }
    }

    private String priority(ExecutableElement method) {
        for (AnnotationMirror mirror : method.getAnnotationMirrors()) {
            if (!mirror.getAnnotationType().toString().equals(EVENT_LINK)) continue;

            for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> value
                    : processingEnv.getElementUtils().getElementValuesWithDefaults(mirror).entrySet()) {
                if (value.getKey().getSimpleName().contentEquals("value")) return "(byte) " + value.getValue().getValue();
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
}