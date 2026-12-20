package sayys.ccapi.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a package, type, constant or method that may still change in any release that changes the middle number of the
 * version. The changelog lists each change. From 1.0, the rest of the API breaks only in a release that changes the
 * first number.
 *
 * <p>On a package it covers every type in it.</p>
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.PACKAGE, ElementType.TYPE, ElementType.FIELD, ElementType.METHOD})
public @interface Experimental {
}
