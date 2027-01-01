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

// Access to memory, internals of strings, and multiplication of 64-bit numbers for JDK 11-17. The `java-18` directory has
// a version for newer JDKs.
//
// Flags and handles are static final fields to be folded by JIT compilers
final class PlatformAccess {
    private static final VarHandle VH_LONG =
            MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);
    private static final VarHandle VH_INT =
            MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);
    private static final VarHandle VH_SHORT =
            MethodHandles.byteArrayViewVarHandle(short[].class, ByteOrder.LITTLE_ENDIAN);
    private static final VarHandle VH_LONG_REVERSED =
            MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.BIG_ENDIAN);
    private static final VarHandle VH_INT_REVERSED =
            MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.BIG_ENDIAN);
    private static final MethodHandle MH_NEW_STRING;
    private static final sun.misc.Unsafe UNSAFE;
    private static final long VALUE_OFFSET;
    // Strings that have only Latin-1 chars are stored by 1 byte per char, others by 2 bytes per char in the native order, or
    // all strings are stored by 2 bytes per char when JVM is started with `-XX:-CompactStrings`. So comparing the number of
    // bytes with the number of chars is enough to know the encoding
    static final boolean STRING_BYTES_ENABLED;
    static final boolean NEW_STRING_ENABLED;
    // A plain scan loop + a single bulk `String.getBytes` copy beats the SWAR loop only when the code is compiled by the
    // Graal JIT of Oracle GraalVM (17+) or GraalVM CE (25+). C2, older GraalVM CE, and GraalVM started with
    // `-XX:-UseJVMCICompiler` are faster with SWAR. Can be overridden with `-Djsoniter_scala.useScanAndBulkCopy=true|false`.
    // SWAR is used when reading of system properties is not permitted by a security manager.
    // Is used only when there is no access to internal bytes of strings
    static final boolean SCAN_AND_BULK_COPY_ENABLED = isScanAndBulkCopyEnabled();

    static {
        sun.misc.Unsafe unsafe = null;
        long valueOffset = 0L;
        MethodHandle newString = null;
        try {
            // Native images and big-endian platforms use public methods of strings
            if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN && System.getProperty("org.graalvm.nativeimage.imagecode") == null) {
                Field valueField = String.class.getDeclaredField("value");
                if (valueField.getType() == byte[].class) {
                    sun.misc.Unsafe u = unsafe();
                    valueOffset = u.objectFieldOffset(valueField);
                    unsafe = u;
                    if (((byte[]) u.getObject("a", valueOffset)).length == 1) { // compact strings are turned on
                        newString = trustedLookup(u)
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
        STRING_BYTES_ENABLED = unsafe != null;
        NEW_STRING_ENABLED = newString != null;
    }

    private PlatformAccess() {
    }

    static void setLong(byte[] buf, int pos, long value) {
        VH_LONG.set(buf, pos, value);
    }

    static long getLong(byte[] buf, int pos) {
        return (long) VH_LONG.get(buf, pos);
    }

    static void setInt(byte[] buf, int pos, int value) {
        VH_INT.set(buf, pos, value);
    }

    static int getInt(byte[] buf, int pos) {
        return (int) VH_INT.get(buf, pos);
    }

    static void setShort(byte[] buf, int pos, short value) {
        VH_SHORT.set(buf, pos, value);
    }

    static short getShort(byte[] buf, int pos) {
        return (short) VH_SHORT.get(buf, pos);
    }

    static void setLongReversed(byte[] buf, int pos, long value) {
        VH_LONG_REVERSED.set(buf, pos, value);
    }

    static int getIntReversed(byte[] buf, int pos) {
        return (int) VH_INT_REVERSED.get(buf, pos);
    }

    static void setIntReversed(byte[] buf, int pos, int value) {
        VH_INT_REVERSED.set(buf, pos, value);
    }

    // Use only when x is negative and y is positive
    static long unsignedMultiplyHigh1(long x, long y) {
        return Math.multiplyHigh(x, y) + y;
    }

    // Use only when y is positive
    static long unsignedMultiplyHigh2(long x, long y) {
        return Math.multiplyHigh(x, y) + ((x >> 63) & y);
    }

    // Use only when both x and y are negative
    static long unsignedMultiplyHigh3(long x, long y) {
        return Math.multiplyHigh(x, y) + x + y;
    }

    // Use only when access is enabled and `s` isn't null. Returned bytes are shared with the string: never modify them, store to
    // fields, or pass to user code, streams, and buffers
    static byte[] stringBytes(String s) {
        return (byte[]) UNSAFE.getObject(s, VALUE_OFFSET);
    }

    // Use only when creation is enabled. The string owns `bs` after that, so pass only a newly allocated array without other
    // references to it, and never modify it later. The `coder` is 0 for Latin-1 chars only, or 1 for
    // UTF-16 chars in the native order when at least one of them isn't a Latin-1 char, otherwise strings will not be equal
    static String newString(byte[] bs, byte coder) throws Throwable {
        return (String) MH_NEW_STRING.invokeExact(bs, coder);
    }

    private static MethodHandles.Lookup trustedLookup(sun.misc.Unsafe unsafe) throws ReflectiveOperationException {
        Field lookupField = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
        return (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(lookupField), unsafe.staticFieldOffset(lookupField));
    }

    private static sun.misc.Unsafe unsafe() throws ReflectiveOperationException {
        Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        return (sun.misc.Unsafe) unsafeField.get(null);
    }

    private static boolean isScanAndBulkCopyEnabled() {
        try {
            String p = System.getProperty("jsoniter_scala.useScanAndBulkCopy");
            if (p != null) return Boolean.parseBoolean(p);
            String vmVersion = System.getProperty("java.vm.version"); // e.g. "25.0.5.1+0-jvmci-25.6-b27"
            String vendorVersion = System.getProperty("java.vendor.version"); // e.g. "Oracle GraalVM 25.5.5..." or "GraalVM CE 25.6.0..."
            return vmVersion != null && vmVersion.contains("-jvmci-") && vendorVersion != null &&
                    (vendorVersion.startsWith("Oracle GraalVM") ||
                            vendorVersion.startsWith("GraalVM CE") && majorVersion(vmVersion) >= 25);
        } catch (SecurityException e) {
            return false;
        }
    }

    private static int majorVersion(String v) { // "25.0.5.1+0-..." -> 25, "17.0.9+9-..." -> 17
        int len = v.length(), n = 0, i = 0;
        while (i < len) {
            int d = v.charAt(i) - '0';
            if (d < 0 || d > 9) break;
            n = n * 10 + d;
            i++;
        }
        return n;
    }
}
