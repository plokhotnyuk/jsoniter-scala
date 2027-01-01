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
import java.lang.reflect.Field;
import java.nio.ByteOrder;

// Direct access to internal bytes of strings for JDK 11-23. The `java-24` directory has a version for newer JDKs, where
// these methods of `sun.misc.Unsafe` are deprecated for removal.
//
// Strings that have only Latin-1 chars are stored by 1 byte per char, others by 2 bytes per char in the native order, or
// all strings are stored by 2 bytes per char when JVM is started with `-XX:-CompactStrings`. So comparing the number of
// bytes with the number of chars is enough to know the encoding.
//
// Flags and handles are static final fields to be folded by JIT compilers
final class StringAccess {
    private static final sun.misc.Unsafe UNSAFE;
    private static final long VALUE_OFFSET;
    private static final MethodHandle MH_NEW_STRING;
    static final boolean ENABLED;
    static final boolean NEW_STRING_ENABLED;

    static {
        sun.misc.Unsafe unsafe = null;
        long valueOffset = 0L;
        MethodHandle newString = null;
        try {
            // Native images and big-endian platforms use public methods of strings
            if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN && System.getProperty("org.graalvm.nativeimage.imagecode") == null) {
                Field valueField = String.class.getDeclaredField("value");
                if (valueField.getType() == byte[].class) {
                    Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                    unsafeField.setAccessible(true);
                    sun.misc.Unsafe u = (sun.misc.Unsafe) unsafeField.get(null);
                    valueOffset = u.objectFieldOffset(valueField);
                    unsafe = u;
                    if (((byte[]) u.getObject("a", valueOffset)).length == 1) { // compact strings are turned on
                        Field lookupField = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
                        newString = ((MethodHandles.Lookup) u.getObject(u.staticFieldBase(lookupField), u.staticFieldOffset(lookupField)))
                            .findConstructor(String.class, MethodType.methodType(void.class, byte[].class, byte.class));
                    }
                }
            }
        } catch (Throwable e) {
            // No access, for example when the `jdk.unsupported` module is absent
        }
        UNSAFE = unsafe;
        VALUE_OFFSET = valueOffset;
        MH_NEW_STRING = newString;
        ENABLED = unsafe != null;
        NEW_STRING_ENABLED = newString != null;
    }

    private StringAccess() {
    }

    // Use only when access is enabled, `s` isn't null, and never modify or expose returned bytes
    static byte[] value(String s) {
        return (byte[]) UNSAFE.getObject(s, VALUE_OFFSET);
    }

    // Use only when creation is enabled, and never modify `bs` after that. The `coder` is 0 for Latin-1 chars only, or 1 for
    // UTF-16 chars in the native order when at least one of them isn't a Latin-1 char, otherwise strings will not be equal
    static String newString(byte[] bs, byte coder) throws Throwable {
        return (String) MH_NEW_STRING.invokeExact(bs, coder);
    }
}
