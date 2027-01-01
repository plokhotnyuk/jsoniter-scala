/*
 * Copyright (c) 2017-2026 Andriy Plokhotnyuk, and respective contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
 * FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
 * COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
 * IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package com.github.plokhotnyuk.jsoniter_scala.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.nio.ByteOrder;

// Direct access to internal bytes of strings for JDK 24+, see comments for the version from the `java` directory.
//
// It is packaged to `META-INF/versions/24` of the multi-release JAR. Start JVM with `--add-opens=java.base/java.lang=ALL-UNNAMED`
// to get access without `sun.misc.Unsafe`. Otherwise, it is used once to get handles, that prints a warning to stderr.
// The `--sun-misc-unsafe-memory-access=allow` option hides the warning, and `--sun-misc-unsafe-memory-access=deny` turns off
// the access, then public methods of strings are used
final class StringAccess {
    private static final VarHandle VH_VALUE;
    private static final MethodHandle MH_NEW_STRING;
    static final boolean ENABLED;
    static final boolean NEW_STRING_ENABLED;

    static {
        VarHandle value = null;
        MethodHandle newString = null;
        try {
            // Native images and big-endian platforms use public methods of strings
            if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN && System.getProperty("org.graalvm.nativeimage.imagecode") == null) {
                MethodHandles.Lookup lookup = stringLookup();
                value = lookup.findVarHandle(String.class, "value", byte[].class);
                if (((byte[]) value.get("a")).length == 1) { // compact strings are turned on
                    newString = lookup.findConstructor(String.class, MethodType.methodType(void.class, byte[].class, byte.class));
                }
            }
        } catch (Throwable e) {
            // No access, for example when it is denied by JVM options
        }
        VH_VALUE = value;
        MH_NEW_STRING = newString;
        ENABLED = value != null;
        NEW_STRING_ENABLED = newString != null;
    }

    private StringAccess() {
    }

    // Use only when access is enabled, `s` isn't null, and never modify or expose returned bytes
    static byte[] value(String s) {
        return (byte[]) VH_VALUE.get(s);
    }

    // Use only when creation is enabled, and never modify `bs` after that. The `coder` is 0 for Latin-1 chars only, or 1 for
    // UTF-16 chars in the native order when at least one of them isn't a Latin-1 char, otherwise strings will not be equal
    static String newString(byte[] bs, byte coder) throws Throwable {
        return (String) MH_NEW_STRING.invokeExact(bs, coder);
    }

    private static MethodHandles.Lookup stringLookup() throws ReflectiveOperationException {
        try {
            return MethodHandles.privateLookupIn(String.class, MethodHandles.lookup());
        } catch (IllegalAccessException e) {
            return trustedLookup();
        }
    }

    private static MethodHandles.Lookup trustedLookup() throws ReflectiveOperationException {
        Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        Field lookupField = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
        return (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(lookupField), unsafe.staticFieldOffset(lookupField));
    }
}
