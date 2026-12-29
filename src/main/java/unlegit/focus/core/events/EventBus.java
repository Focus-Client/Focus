package unlegit.focus.core.events;

import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.interfaces.Event;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

// best event bus yet? thanks, Claude for optimizing my shitty code.
// no more reflection: the kayasaka method - sunsuke!

public class EventBus {
    private static final Comparator<Listener> PRIORITY_COMPARATOR = Comparator.comparingInt(l -> l.priority);
    private static final Listener[] EMPTY = new Listener[0];

    private final Map<Class<?>, Listener[]> listeners = new ConcurrentHashMap<>();
    private final Map<Object, List<Listener>> subscribed = new IdentityHashMap<>();
    private final Object lock = new Object();

    public void subscribe(Object... objects) {
        for (Object object : objects) {
            subscribe(object);
        }
    }

    public void subscribe(Object obj) {
        if (obj == null) return;

        synchronized (lock) {
            if (subscribed.containsKey(obj)) return;

            Link[] links = GeneratedEventLinks.of(obj);
            if (links == null || links.length == 0) return;

            List<Listener> created = new ArrayList<>(links.length);
            Map<Class<?>, List<Listener>> grouped = new IdentityHashMap<>();
            String ownerName = obj.getClass().getSimpleName();

            for (Link link : links) {
                Listener listener = new Listener(obj, link.eventClass, link.priority, link.invoker,
                        ownerName, link.methodName, link.eventClass.getSimpleName());
                created.add(listener);
                grouped.computeIfAbsent(link.eventClass, k -> new ArrayList<>()).add(listener);
            }

            if (created.isEmpty()) return;
            subscribed.put(obj, created);

            for (Map.Entry<Class<?>, List<Listener>> entry : grouped.entrySet()) {
                Listener[] old = listeners.getOrDefault(entry.getKey(), EMPTY);
                List<Listener> added = entry.getValue();
                Listener[] merged = Arrays.copyOf(old, old.length + added.size());
                for (int i = 0; i < added.size(); i++) {
                    merged[old.length + i] = added.get(i);
                }
                Arrays.sort(merged, PRIORITY_COMPARATOR);
                listeners.put(entry.getKey(), merged);
            }
        }
    }

    /** Registers one callback per owner/event type without scanning methods or annotations. */
    public <E extends Event> void subscribe(Object owner, Class<E> eventClass, Consumer<? super E> callback) {
        subscribe(owner, eventClass, EventPriority.MEDIUM, callback);
    }

    @SuppressWarnings("unchecked")
    public <E extends Event> void subscribe(Object owner, Class<E> eventClass, int priority, Consumer<? super E> callback) {
        Objects.requireNonNull(owner);
        Objects.requireNonNull(eventClass);
        Objects.requireNonNull(callback);

        synchronized (lock) {
            List<Listener> owned = subscribed.computeIfAbsent(owner, key -> new ArrayList<>());
            for (Listener listener : owned) {
                if (listener.eventClass == eventClass) return;
            }

            // post() indexes by exact class identity, so the generic callback receives only E.
            Listener listener = new Listener(owner, eventClass, priority, event -> callback.accept((E) event),
                    "direct listener", "callback", "event");
            owned.add(listener);
            Listener[] old = listeners.getOrDefault(eventClass, EMPTY);
            Listener[] merged = Arrays.copyOf(old, old.length + 1);
            merged[old.length] = listener;
            Arrays.sort(merged, PRIORITY_COMPARATOR);
            listeners.put(eventClass, merged);
        }
    }

    public void unsubscribe(Object obj) {
        if (obj == null) return;

        synchronized (lock) {
            List<Listener> removed = subscribed.remove(obj);
            if (removed == null) return;

            Set<Class<?>> affected = new LinkedHashSet<>();
            for (Listener listener : removed) {
                affected.add(listener.eventClass);
            }

            for (Class<?> eventClass : affected) {
                Listener[] old = listeners.get(eventClass);
                if (old == null) continue;

                int keep = 0;
                for (Listener listener : old) {
                    if (listener.owner != obj) keep++;
                }

                if (keep == 0) {
                    listeners.remove(eventClass);
                    continue;
                }

                Listener[] next = new Listener[keep];
                int index = 0;
                for (Listener listener : old) {
                    if (listener.owner != obj) next[index++] = listener;
                }
                listeners.put(eventClass, next);
            }
        }
    }

    public Event post(Event event) {
        Listener[] snapshot = listeners.get(event.getClass());
        if (snapshot != null) {
            for (Listener listener : snapshot) {
                invoke(listener, event);
            }
        }
        return event;
    }

    public Consumer<Object> listener(Object owner, Class<? extends Event> eventClass) {
        Listener[] snapshot = listeners.get(eventClass);
        if (snapshot == null) {
            return null;
        }

        for (Listener listener : snapshot) {
            if (listener.owner == owner) {
                return listener.invoker;
            }
        }

        return null;
    }

    private void invoke(Listener listener, Event event) {
        try {
            listener.invoker.accept(event);
        } catch (Throwable t) {
            System.err.println("[EventBus] " + listener.ownerName + "." + listener.methodName
                    + " threw while handling " + listener.eventName);
            t.printStackTrace();
        }
    }

    static final class Link {
        final Class<?> eventClass;
        final int priority;
        final Consumer<Object> invoker;
        final String methodName;

        Link(Class<?> eventClass, int priority, Consumer<Object> invoker, String methodName) {
            this.eventClass = eventClass;
            this.priority = priority;
            this.invoker = invoker;
            this.methodName = methodName;
        }
    }

    private static final class Listener {
        final Object owner;
        final Class<?> eventClass;
        final int priority;
        final Consumer<Object> invoker;
        final String ownerName;
        final String methodName;
        final String eventName;

        Listener(Object owner, Class<?> eventClass, int priority, Consumer<Object> invoker,
                 String ownerName, String methodName, String eventName) {
            this.owner = owner;
            this.eventClass = eventClass;
            this.priority = priority;
            this.invoker = invoker;
            this.ownerName = ownerName;
            this.methodName = methodName;
            this.eventName = eventName;
        }
    }
}