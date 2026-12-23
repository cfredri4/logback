/*
 * Logback: the reliable, generic, fast and flexible logging framework.
 * Copyright (C) 1999-2026, QOS.ch. All rights reserved.
 *
 * This program and the accompanying materials are dual-licensed under
 * either the terms of the Eclipse Public License v2.0 as published by
 * the Eclipse Foundation
 *
 *   or (per the licensee's choosing)
 *
 * under the terms of the GNU Lesser General Public License version 2.1
 * as published by the Free Software Foundation.
 */
package ch.qos.logback.classic.spi;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CallerDataTest {

    @Test
    public void testBasic() {
        Throwable t = new Throwable();
        StackTraceElement[] steArray = t.getStackTrace();

        StackTraceElement[] cda = CallerData.extract(t, CallerDataTest.class.getName(), 100, null);
        Arrays.stream(cda).forEach( ste -> System.out.println(ste));
        assertNotNull(cda);
        assertTrue(cda.length > 0);
        assertEquals(steArray.length - 1, cda.length);
    }

    /**
     * This test verifies that in case caller data cannot be extracted,
     * CallerData.extract does not throw an exception
     *
     */
    @Test
    public void testDeferredProcessing() {
        StackTraceElement[] cda = CallerData.extract(new Throwable(), "com.inexistent.foo", 10, null);
        assertNotNull(cda);
        assertEquals(0, cda.length);
    }

    @Test
    public void testExtractFromCurrentThread() {
        StackTraceElement[][] results = new StackTraceElement[2][];
        for (int i = 0; i < results.length; i++) {
            results[i] = InvokingClass.extract(i == 1, Integer.MAX_VALUE, null);
        }

        assertTrue(results[1].length > 0);
        assertEquals(CallerDataTest.class.getName(), results[1][0].getClassName());
        assertEquals("testExtractFromCurrentThread", results[1][0].getMethodName());
        assertArrayEquals(results[0], results[1]);
    }

    @Test
    public void testExtractFromCurrentThreadMaxDepth() {
        assertEquals(0, extractAtDepth(8, 0).length);
        assertEquals(1, extractAtDepth(8, 1).length);
        assertEquals(8, extractAtDepth(8, 8).length);
    }

    @Test
    public void testExtractFromCurrentThreadDeferredProcessing() {
        StackTraceElement[] cda = CallerData.extractFromCurrentThread("com.inexistent.foo", 10, null);
        assertNotNull(cda);
        assertEquals(0, cda.length);

        // The extraction method itself must not be considered the framework boundary.
        cda = CallerData.extractFromCurrentThread(CallerData.class.getName(), 10, null);
        assertEquals(0, cda.length);
    }

    @Test
    public void testExtractFromCurrentThreadFrameworkPackages() {
        StackTraceElement[] cda = FrameworkWrapper.extract(null);
        assertEquals(FrameworkWrapper.class.getName(), cda[0].getClassName());

        cda = FrameworkWrapper.extract(List.of(FrameworkWrapper.class.getName()));
        assertEquals(CallerDataTest.class.getName(), cda[0].getClassName());
        assertEquals("testExtractFromCurrentThreadFrameworkPackages", cda[0].getMethodName());
    }

    @Test
    public void testExtractFromCurrentThreadReflectiveInvocation() throws Exception {
        Method method = InvokingClass.class.getDeclaredMethod("extract", boolean.class, int.class, List.class);
        StackTraceElement[][] results = new StackTraceElement[2][];
        for (int i = 0; i < results.length; i++) {
            results[i] = (StackTraceElement[]) method.invoke(null, i == 1, 100, null);
        }

        assertTrue(Arrays.stream(results[0]).anyMatch(frame -> Method.class.getName().equals(frame.getClassName())));
        assertArrayEquals(results[0], results[1]);
    }

    private StackTraceElement[] extractAtDepth(int depth, int maxDepth) {
        if (depth == 0) {
            return InvokingClass.extract(true, maxDepth, null);
        }
        return extractAtDepth(depth - 1, maxDepth);
    }

    private static class InvokingClass {
        static StackTraceElement[] extract(boolean useStackWalker, int maxDepth, List<String> frameworkPackageList) {
            if (useStackWalker) {
                return CallerData.extractFromCurrentThread(InvokingClass.class.getName(), maxDepth, frameworkPackageList);
            }
            return CallerData.extract(new Throwable(), InvokingClass.class.getName(), maxDepth, frameworkPackageList);
        }
    }

    private static class FrameworkWrapper {
        static StackTraceElement[] extract(List<String> frameworkPackageList) {
            return InvokingClass.extract(true, 1, frameworkPackageList);
        }
    }

}
