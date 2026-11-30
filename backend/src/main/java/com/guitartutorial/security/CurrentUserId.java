package com.guitartutorial.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects the ID of the signed-in user into a controller parameter of type {@code Long}.
 * When {@link #required()} is true (the default) and nobody is signed in, the request
 * fails with 401; otherwise the parameter is {@code null}.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUserId {

    boolean required() default true;
}
