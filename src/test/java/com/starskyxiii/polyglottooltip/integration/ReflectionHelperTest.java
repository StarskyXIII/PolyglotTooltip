package com.starskyxiii.polyglottooltip.integration;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ReflectionHelperTest {
    private interface Named {
        default String label(String suffix) {
            return "default" + suffix;
        }
    }

    private static class Parent {
        private static final String KIND = "parent";
        private final int value = 7;

        private int label(int suffix) {
            return value + suffix;
        }
    }

    private static class Child extends Parent implements Named {
        private void fail() {
            throw new NoClassDefFoundError("optional dependency");
        }
    }

    @Test
    void resolvesExactOverloadsAcrossInterfacesAndSuperclasses() {
        Child child = new Child();
        Method numeric = ReflectionHelper.findMethod(Child.class, "label", int.class).get();
        Method text = ReflectionHelper.findMethod(Child.class, "label", String.class).get();
        assertEquals(Optional.of(9), ReflectionHelper.invoke(numeric, child, 2));
        assertEquals(Optional.of("default!"), ReflectionHelper.invoke(text, child, "!"));
        assertFalse(ReflectionHelper.findDeclaredMethod(Child.class, "label", String.class).isPresent());
        assertFalse(ReflectionHelper.findPublicMethod(Child.class, "label", int.class).isPresent());
    }

    @Test
    void readsInheritedInstanceAndStaticFields() {
        Child child = new Child();
        assertEquals(Parent.class, ReflectionHelper.findField(Child.class, "value").get().getDeclaringClass());
        assertEquals(Optional.of(7), ReflectionHelper.readField(child, "value", Integer.class));
        assertEquals(Optional.of("parent"), ReflectionHelper.readStaticField(Child.class, "KIND"));
        assertFalse(ReflectionHelper.readDeclaredField(child, "value").isPresent());
    }

    @Test
    void cachesMissingMembersPerSignature() {
        AtomicInteger scans = new AtomicInteger();
        ReflectionHelper.MemberCache<Method> cache = new ReflectionHelper.MemberCache<>((type, name, parameters) -> {
            scans.incrementAndGet();
            return type.getDeclaredMethod(name, parameters);
        });
        for (int i = 0; i < 2; i++) {
            assertFalse(cache.find(Child.class, "missing").isPresent());
            assertFalse(cache.find(Child.class, "missing", int.class).isPresent());
        }
        assertEquals(2, scans.get());
    }

    @Test
    void logsRepeatedInvocationFailuresOnceWithTheirOriginalCause() {
        Logger logger = (Logger) LogManager.getLogger(ReflectionHelper.class);
        List<Throwable> errors = new ArrayList<>();
        AbstractAppender appender = new AbstractAppender("reflection-test", null, null, true) {
            @Override
            public void append(LogEvent event) {
                if (event.getMessage().getFormattedMessage().contains(Child.class.getName() + "#fail")) {
                    errors.add(event.getThrown());
                }
            }
        };
        Level previous = logger.getLevel();
        appender.start();
        logger.addAppender(appender);
        try {
            logger.setLevel(Level.WARN);
            Child child = new Child();
            assertFalse(ReflectionHelper.invokeMethod(child, "fail").isPresent());
            assertFalse(ReflectionHelper.invokeMethod(child, "fail").isPresent());
            assertEquals(1, errors.size());
            assertTrue(errors.get(0) instanceof NoClassDefFoundError);
        } finally {
            logger.setLevel(previous);
            logger.removeAppender(appender);
            appender.stop();
        }
    }
}
