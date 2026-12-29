package unlegit.focus.core.events.annotations;


import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface EventPriority {

    // note to self: these are in order of priority, from lowest to highest.
    // the lower the priority, the later it will be called.
    // the higher the priority, the earlier it will be called.

    byte VERY_LOW = 0;
    byte LOW = 1;
    byte MEDIUM = 2;
    byte HIGH = 3;
    byte VERY_HIGH = 4;
}
