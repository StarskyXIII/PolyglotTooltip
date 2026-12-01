package com.starskyxiii.polyglottooltip.integration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.invoke.MethodType;
import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ReflectionHelper {
    private static final Logger LOGGER = LogManager.getLogger(ReflectionHelper.class);
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();
    private static final Class<?>[] NO_PARAMETERS = new Class<?>[0];

    private static final MemberCache<Field> FIELDS = new MemberCache<>((owner, name, parameters) -> {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            try {
                return type.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Continue with the superclass.
            }
        }
        throw new NoSuchFieldException(name);
    });
    private static final MemberCache<Field> DECLARED_FIELDS =
            new MemberCache<>((owner, name, parameters) -> owner.getDeclaredField(name));
    private static final MemberCache<Method> PUBLIC_METHODS = new MemberCache<>(Class::getMethod);
    private static final MemberCache<Method> DECLARED_METHODS = new MemberCache<>(Class::getDeclaredMethod);
    private static final MemberCache<Method> METHODS = new MemberCache<>((owner, name, parameters) -> {
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException missingPublicMethod) {
            for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
                try {
                    return type.getDeclaredMethod(name, parameters);
                } catch (NoSuchMethodException ignored) {
                    // Continue with the superclass.
                }
            }
            throw missingPublicMethod;
        }
    });

    private ReflectionHelper() {
    }

    public static Optional<Object> readField(Object target, String fieldName) {
        return findField(target.getClass(), fieldName).flatMap(field -> read(field, target));
    }

    public static <T> Optional<T> readField(Object target, String fieldName, Class<T> fieldType) {
        return readField(target, fieldName).filter(fieldType::isInstance).map(fieldType::cast);
    }

    public static Optional<Object> readStaticField(Class<?> owner, String name) {
        return findField(owner, name).flatMap(field -> read(field, null));
    }

    public static Optional<Object> readDeclaredField(Object target, String name) {
        return DECLARED_FIELDS.find(target.getClass(), name, NO_PARAMETERS).flatMap(field -> read(field, target));
    }

    private static Optional<Object> read(Field field, Object target) {
        try {
            return Optional.ofNullable(field.get(target));
        } catch (IllegalAccessException | RuntimeException | LinkageError error) {
            report(field.getDeclaringClass(), field.getName(), error);
            return Optional.empty();
        }
    }

    public static Optional<Field> findField(Class<?> owner, String name) {
        return FIELDS.find(owner, name, NO_PARAMETERS);
    }

    public static Optional<Method> findMethod(Class<?> owner, String name) {
        return findMethod(owner, name, NO_PARAMETERS);
    }

    public static Optional<Method> findMethod(Class<?> owner, String name, Class<?>... parameters) {
        return METHODS.find(owner, name, parameters);
    }

    public static Optional<Method> findPublicMethod(Class<?> owner, String name, Class<?>... parameters) {
        return PUBLIC_METHODS.find(owner, name, parameters);
    }

    public static Optional<Method> findDeclaredMethod(Class<?> owner, String name, Class<?>... parameters) {
        return DECLARED_METHODS.find(owner, name, parameters);
    }

    public static Optional<Object> invokeMethod(Object target, String name) {
        return findMethod(target.getClass(), name).flatMap(method -> invoke(method, target));
    }

    public static <T> Optional<T> invokeMethod(Object target, String name, Class<T> resultType) {
        return invokeMethod(target, name).filter(resultType::isInstance).map(resultType::cast);
    }

    public static Optional<Object> invoke(Method method, Object target, Object... arguments) {
        try {
            return Optional.ofNullable(method.invoke(target, arguments));
        } catch (InvocationTargetException error) {
            report(method.getDeclaringClass(), method.getName(), error.getCause());
        } catch (IllegalAccessException | RuntimeException | LinkageError error) {
            report(method.getDeclaringClass(), method.getName(), error);
        }
        return Optional.empty();
    }

    private static void report(Class<?> owner, String name, Throwable error) {
        String member = owner.getName() + "#" + name;
        if (REPORTED.add(member + "|" + error.getClass().getName())) {
            LOGGER.warn("Could not access optional integration member " + member, error);
        }
    }

    interface Lookup<T> {
        T find(Class<?> owner, String name, Class<?>[] parameters) throws ReflectiveOperationException;
    }

    static final class MemberCache<T extends AccessibleObject> {
        private final Lookup<T> lookup;
        private final ClassValue<Map<Object, Optional<T>>> members = new ClassValue<Map<Object, Optional<T>>>() {
            @Override
            protected Map<Object, Optional<T>> computeValue(Class<?> type) {
                return new ConcurrentHashMap<>();
            }
        };

        MemberCache(Lookup<T> lookup) {
            this.lookup = lookup;
        }

        Optional<T> find(Class<?> owner, String name, Class<?>... parameters) {
            Object key = parameters.length == 0 ? name : Arrays.asList(name, MethodType.methodType(void.class, parameters));
            return members.get(owner).computeIfAbsent(key, unused -> {
                try {
                    T member = lookup.find(owner, name, parameters);
                    member.setAccessible(true);
                    return Optional.of(member);
                } catch (NoSuchMethodException | NoSuchFieldException ignored) {
                    return Optional.empty();
                } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                    report(owner, name, error);
                    return Optional.empty();
                }
            });
        }
    }
}
