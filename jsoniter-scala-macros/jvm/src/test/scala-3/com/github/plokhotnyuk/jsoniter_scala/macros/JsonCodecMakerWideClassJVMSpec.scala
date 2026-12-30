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

package com.github.plokhotnyuk.jsoniter_scala.macros

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker._
import com.github.plokhotnyuk.jsoniter_scala.opt.Opt

case class OptFields144(
  f0: Opt[Int], f1: Opt[Long], f2: Opt[Double], f3: Opt[Boolean], f4: Opt[String], f5: Opt[Int],
  f6: Opt[Long], f7: Opt[Double], f8: Opt[Boolean], f9: Opt[String], f10: Opt[Int], f11: Opt[Long],
  f12: Opt[Double], f13: Opt[Boolean], f14: Opt[String], f15: Opt[Int], f16: Opt[Long], f17: Opt[Double],
  f18: Opt[Boolean], f19: Opt[String], f20: Opt[Int], f21: Opt[Long], f22: Opt[Double], f23: Opt[Boolean],
  f24: Opt[String], f25: Opt[Int], f26: Opt[Long], f27: Opt[Double], f28: Opt[Boolean], f29: Opt[String],
  f30: Opt[Int], f31: Opt[Long], f32: Opt[Double], f33: Opt[Boolean], f34: Opt[String], f35: Opt[Int],
  f36: Opt[Long], f37: Opt[Double], f38: Opt[Boolean], f39: Opt[String], f40: Opt[Int], f41: Opt[Long],
  f42: Opt[Double], f43: Opt[Boolean], f44: Opt[String], f45: Opt[Int], f46: Opt[Long], f47: Opt[Double],
  f48: Opt[Boolean], f49: Opt[String], f50: Opt[Int], f51: Opt[Long], f52: Opt[Double], f53: Opt[Boolean],
  f54: Opt[String], f55: Opt[Int], f56: Opt[Long], f57: Opt[Double], f58: Opt[Boolean], f59: Opt[String],
  f60: Opt[Int], f61: Opt[Long], f62: Opt[Double], f63: Opt[Boolean], f64: Opt[String], f65: Opt[Int],
  f66: Opt[Long], f67: Opt[Double], f68: Opt[Boolean], f69: Opt[String], f70: Opt[Int], f71: Opt[Long],
  f72: Opt[Double], f73: Opt[Boolean], f74: Opt[String], f75: Opt[Int], f76: Opt[Long], f77: Opt[Double],
  f78: Opt[Boolean], f79: Opt[String], f80: Opt[Int], f81: Opt[Long], f82: Opt[Double], f83: Opt[Boolean],
  f84: Opt[String], f85: Opt[Int], f86: Opt[Long], f87: Opt[Double], f88: Opt[Boolean], f89: Opt[String],
  f90: Opt[Int], f91: Opt[Long], f92: Opt[Double], f93: Opt[Boolean], f94: Opt[String], f95: Opt[Int],
  f96: Opt[Long], f97: Opt[Double], f98: Opt[Boolean], f99: Opt[String], f100: Opt[Int], f101: Opt[Long],
  f102: Opt[Double], f103: Opt[Boolean], f104: Opt[String], f105: Opt[Int], f106: Opt[Long], f107: Opt[Double],
  f108: Opt[Boolean], f109: Opt[String], f110: Opt[Int], f111: Opt[Long], f112: Opt[Double], f113: Opt[Boolean],
  f114: Opt[String], f115: Opt[Int], f116: Opt[Long], f117: Opt[Double], f118: Opt[Boolean], f119: Opt[String],
  f120: Opt[Int], f121: Opt[Long], f122: Opt[Double], f123: Opt[Boolean], f124: Opt[String], f125: Opt[Int],
  f126: Opt[Long], f127: Opt[Double], f128: Opt[Boolean], f129: Opt[String], f130: Opt[Int], f131: Opt[Long],
  f132: Opt[Double], f133: Opt[Boolean], f134: Opt[String], f135: Opt[Int], f136: Opt[Long], f137: Opt[Double],
  f138: Opt[Boolean], f139: Opt[String], f140: Opt[Int], f141: Opt[Long], f142: Opt[Double], f143: Opt[Boolean]
)

case class OptDefaults144(
  f0: Opt[Int] = Opt.empty, f1: Opt[Long] = Opt.empty, f2: Opt[Double] = Opt.empty, f3: Opt[Boolean] = Opt.empty, f4: Opt[String] = Opt.empty, f5: Opt[Int] = Opt.empty,
  f6: Opt[Long] = Opt.empty, f7: Opt[Double] = Opt.empty, f8: Opt[Boolean] = Opt.empty, f9: Opt[String] = Opt.empty, f10: Opt[Int] = Opt.empty, f11: Opt[Long] = Opt.empty,
  f12: Opt[Double] = Opt.empty, f13: Opt[Boolean] = Opt.empty, f14: Opt[String] = Opt.empty, f15: Opt[Int] = Opt.empty, f16: Opt[Long] = Opt.empty, f17: Opt[Double] = Opt.empty,
  f18: Opt[Boolean] = Opt.empty, f19: Opt[String] = Opt.empty, f20: Opt[Int] = Opt.empty, f21: Opt[Long] = Opt.empty, f22: Opt[Double] = Opt.empty, f23: Opt[Boolean] = Opt.empty,
  f24: Opt[String] = Opt.empty, f25: Opt[Int] = Opt.empty, f26: Opt[Long] = Opt.empty, f27: Opt[Double] = Opt.empty, f28: Opt[Boolean] = Opt.empty, f29: Opt[String] = Opt.empty,
  f30: Opt[Int] = Opt.empty, f31: Opt[Long] = Opt.empty, f32: Opt[Double] = Opt.empty, f33: Opt[Boolean] = Opt.empty, f34: Opt[String] = Opt.empty, f35: Opt[Int] = Opt.empty,
  f36: Opt[Long] = Opt.empty, f37: Opt[Double] = Opt.empty, f38: Opt[Boolean] = Opt.empty, f39: Opt[String] = Opt.empty, f40: Opt[Int] = Opt.empty, f41: Opt[Long] = Opt.empty,
  f42: Opt[Double] = Opt.empty, f43: Opt[Boolean] = Opt.empty, f44: Opt[String] = Opt.empty, f45: Opt[Int] = Opt.empty, f46: Opt[Long] = Opt.empty, f47: Opt[Double] = Opt.empty,
  f48: Opt[Boolean] = Opt.empty, f49: Opt[String] = Opt.empty, f50: Opt[Int] = Opt.empty, f51: Opt[Long] = Opt.empty, f52: Opt[Double] = Opt.empty, f53: Opt[Boolean] = Opt.empty,
  f54: Opt[String] = Opt.empty, f55: Opt[Int] = Opt.empty, f56: Opt[Long] = Opt.empty, f57: Opt[Double] = Opt.empty, f58: Opt[Boolean] = Opt.empty, f59: Opt[String] = Opt.empty,
  f60: Opt[Int] = Opt.empty, f61: Opt[Long] = Opt.empty, f62: Opt[Double] = Opt.empty, f63: Opt[Boolean] = Opt.empty, f64: Opt[String] = Opt.empty, f65: Opt[Int] = Opt.empty,
  f66: Opt[Long] = Opt.empty, f67: Opt[Double] = Opt.empty, f68: Opt[Boolean] = Opt.empty, f69: Opt[String] = Opt.empty, f70: Opt[Int] = Opt.empty, f71: Opt[Long] = Opt.empty,
  f72: Opt[Double] = Opt.empty, f73: Opt[Boolean] = Opt.empty, f74: Opt[String] = Opt.empty, f75: Opt[Int] = Opt.empty, f76: Opt[Long] = Opt.empty, f77: Opt[Double] = Opt.empty,
  f78: Opt[Boolean] = Opt.empty, f79: Opt[String] = Opt.empty, f80: Opt[Int] = Opt.empty, f81: Opt[Long] = Opt.empty, f82: Opt[Double] = Opt.empty, f83: Opt[Boolean] = Opt.empty,
  f84: Opt[String] = Opt.empty, f85: Opt[Int] = Opt.empty, f86: Opt[Long] = Opt.empty, f87: Opt[Double] = Opt.empty, f88: Opt[Boolean] = Opt.empty, f89: Opt[String] = Opt.empty,
  f90: Opt[Int] = Opt.empty, f91: Opt[Long] = Opt.empty, f92: Opt[Double] = Opt.empty, f93: Opt[Boolean] = Opt.empty, f94: Opt[String] = Opt.empty, f95: Opt[Int] = Opt.empty,
  f96: Opt[Long] = Opt.empty, f97: Opt[Double] = Opt.empty, f98: Opt[Boolean] = Opt.empty, f99: Opt[String] = Opt.empty, f100: Opt[Int] = Opt.empty, f101: Opt[Long] = Opt.empty,
  f102: Opt[Double] = Opt.empty, f103: Opt[Boolean] = Opt.empty, f104: Opt[String] = Opt.empty, f105: Opt[Int] = Opt.empty, f106: Opt[Long] = Opt.empty, f107: Opt[Double] = Opt.empty,
  f108: Opt[Boolean] = Opt.empty, f109: Opt[String] = Opt.empty, f110: Opt[Int] = Opt.empty, f111: Opt[Long] = Opt.empty, f112: Opt[Double] = Opt.empty, f113: Opt[Boolean] = Opt.empty,
  f114: Opt[String] = Opt.empty, f115: Opt[Int] = Opt.empty, f116: Opt[Long] = Opt.empty, f117: Opt[Double] = Opt.empty, f118: Opt[Boolean] = Opt.empty, f119: Opt[String] = Opt.empty,
  f120: Opt[Int] = Opt.empty, f121: Opt[Long] = Opt.empty, f122: Opt[Double] = Opt.empty, f123: Opt[Boolean] = Opt.empty, f124: Opt[String] = Opt.empty, f125: Opt[Int] = Opt.empty,
  f126: Opt[Long] = Opt.empty, f127: Opt[Double] = Opt.empty, f128: Opt[Boolean] = Opt.empty, f129: Opt[String] = Opt.empty, f130: Opt[Int] = Opt.empty, f131: Opt[Long] = Opt.empty,
  f132: Opt[Double] = Opt.empty, f133: Opt[Boolean] = Opt.empty, f134: Opt[String] = Opt.empty, f135: Opt[Int] = Opt.empty, f136: Opt[Long] = Opt.empty, f137: Opt[Double] = Opt.empty,
  f138: Opt[Boolean] = Opt.empty, f139: Opt[String] = Opt.empty, f140: Opt[Int] = Opt.empty, f141: Opt[Long] = Opt.empty, f142: Opt[Double] = Opt.empty, f143: Opt[Boolean] = Opt.empty
)

case class NullableFields144(
  f0: String | Null, f1: List[Int] | Null, f2: BigInt | Null, f3: String | Null, f4: List[Int] | Null, f5: BigInt | Null,
  f6: String | Null, f7: List[Int] | Null, f8: BigInt | Null, f9: String | Null, f10: List[Int] | Null, f11: BigInt | Null,
  f12: String | Null, f13: List[Int] | Null, f14: BigInt | Null, f15: String | Null, f16: List[Int] | Null, f17: BigInt | Null,
  f18: String | Null, f19: List[Int] | Null, f20: BigInt | Null, f21: String | Null, f22: List[Int] | Null, f23: BigInt | Null,
  f24: String | Null, f25: List[Int] | Null, f26: BigInt | Null, f27: String | Null, f28: List[Int] | Null, f29: BigInt | Null,
  f30: String | Null, f31: List[Int] | Null, f32: BigInt | Null, f33: String | Null, f34: List[Int] | Null, f35: BigInt | Null,
  f36: String | Null, f37: List[Int] | Null, f38: BigInt | Null, f39: String | Null, f40: List[Int] | Null, f41: BigInt | Null,
  f42: String | Null, f43: List[Int] | Null, f44: BigInt | Null, f45: String | Null, f46: List[Int] | Null, f47: BigInt | Null,
  f48: String | Null, f49: List[Int] | Null, f50: BigInt | Null, f51: String | Null, f52: List[Int] | Null, f53: BigInt | Null,
  f54: String | Null, f55: List[Int] | Null, f56: BigInt | Null, f57: String | Null, f58: List[Int] | Null, f59: BigInt | Null,
  f60: String | Null, f61: List[Int] | Null, f62: BigInt | Null, f63: String | Null, f64: List[Int] | Null, f65: BigInt | Null,
  f66: String | Null, f67: List[Int] | Null, f68: BigInt | Null, f69: String | Null, f70: List[Int] | Null, f71: BigInt | Null,
  f72: String | Null, f73: List[Int] | Null, f74: BigInt | Null, f75: String | Null, f76: List[Int] | Null, f77: BigInt | Null,
  f78: String | Null, f79: List[Int] | Null, f80: BigInt | Null, f81: String | Null, f82: List[Int] | Null, f83: BigInt | Null,
  f84: String | Null, f85: List[Int] | Null, f86: BigInt | Null, f87: String | Null, f88: List[Int] | Null, f89: BigInt | Null,
  f90: String | Null, f91: List[Int] | Null, f92: BigInt | Null, f93: String | Null, f94: List[Int] | Null, f95: BigInt | Null,
  f96: String | Null, f97: List[Int] | Null, f98: BigInt | Null, f99: String | Null, f100: List[Int] | Null, f101: BigInt | Null,
  f102: String | Null, f103: List[Int] | Null, f104: BigInt | Null, f105: String | Null, f106: List[Int] | Null, f107: BigInt | Null,
  f108: String | Null, f109: List[Int] | Null, f110: BigInt | Null, f111: String | Null, f112: List[Int] | Null, f113: BigInt | Null,
  f114: String | Null, f115: List[Int] | Null, f116: BigInt | Null, f117: String | Null, f118: List[Int] | Null, f119: BigInt | Null,
  f120: String | Null, f121: List[Int] | Null, f122: BigInt | Null, f123: String | Null, f124: List[Int] | Null, f125: BigInt | Null,
  f126: String | Null, f127: List[Int] | Null, f128: BigInt | Null, f129: String | Null, f130: List[Int] | Null, f131: BigInt | Null,
  f132: String | Null, f133: List[Int] | Null, f134: BigInt | Null, f135: String | Null, f136: List[Int] | Null, f137: BigInt | Null,
  f138: String | Null, f139: List[Int] | Null, f140: BigInt | Null, f141: String | Null, f142: List[Int] | Null, f143: BigInt | Null
)

case class NullableDefaults144(
  f0: String | Null = null, f1: List[Int] | Null = null, f2: BigInt | Null = null, f3: String | Null = null, f4: List[Int] | Null = null, f5: BigInt | Null = null,
  f6: String | Null = null, f7: List[Int] | Null = null, f8: BigInt | Null = null, f9: String | Null = null, f10: List[Int] | Null = null, f11: BigInt | Null = null,
  f12: String | Null = null, f13: List[Int] | Null = null, f14: BigInt | Null = null, f15: String | Null = null, f16: List[Int] | Null = null, f17: BigInt | Null = null,
  f18: String | Null = null, f19: List[Int] | Null = null, f20: BigInt | Null = null, f21: String | Null = null, f22: List[Int] | Null = null, f23: BigInt | Null = null,
  f24: String | Null = null, f25: List[Int] | Null = null, f26: BigInt | Null = null, f27: String | Null = null, f28: List[Int] | Null = null, f29: BigInt | Null = null,
  f30: String | Null = null, f31: List[Int] | Null = null, f32: BigInt | Null = null, f33: String | Null = null, f34: List[Int] | Null = null, f35: BigInt | Null = null,
  f36: String | Null = null, f37: List[Int] | Null = null, f38: BigInt | Null = null, f39: String | Null = null, f40: List[Int] | Null = null, f41: BigInt | Null = null,
  f42: String | Null = null, f43: List[Int] | Null = null, f44: BigInt | Null = null, f45: String | Null = null, f46: List[Int] | Null = null, f47: BigInt | Null = null,
  f48: String | Null = null, f49: List[Int] | Null = null, f50: BigInt | Null = null, f51: String | Null = null, f52: List[Int] | Null = null, f53: BigInt | Null = null,
  f54: String | Null = null, f55: List[Int] | Null = null, f56: BigInt | Null = null, f57: String | Null = null, f58: List[Int] | Null = null, f59: BigInt | Null = null,
  f60: String | Null = null, f61: List[Int] | Null = null, f62: BigInt | Null = null, f63: String | Null = null, f64: List[Int] | Null = null, f65: BigInt | Null = null,
  f66: String | Null = null, f67: List[Int] | Null = null, f68: BigInt | Null = null, f69: String | Null = null, f70: List[Int] | Null = null, f71: BigInt | Null = null,
  f72: String | Null = null, f73: List[Int] | Null = null, f74: BigInt | Null = null, f75: String | Null = null, f76: List[Int] | Null = null, f77: BigInt | Null = null,
  f78: String | Null = null, f79: List[Int] | Null = null, f80: BigInt | Null = null, f81: String | Null = null, f82: List[Int] | Null = null, f83: BigInt | Null = null,
  f84: String | Null = null, f85: List[Int] | Null = null, f86: BigInt | Null = null, f87: String | Null = null, f88: List[Int] | Null = null, f89: BigInt | Null = null,
  f90: String | Null = null, f91: List[Int] | Null = null, f92: BigInt | Null = null, f93: String | Null = null, f94: List[Int] | Null = null, f95: BigInt | Null = null,
  f96: String | Null = null, f97: List[Int] | Null = null, f98: BigInt | Null = null, f99: String | Null = null, f100: List[Int] | Null = null, f101: BigInt | Null = null,
  f102: String | Null = null, f103: List[Int] | Null = null, f104: BigInt | Null = null, f105: String | Null = null, f106: List[Int] | Null = null, f107: BigInt | Null = null,
  f108: String | Null = null, f109: List[Int] | Null = null, f110: BigInt | Null = null, f111: String | Null = null, f112: List[Int] | Null = null, f113: BigInt | Null = null,
  f114: String | Null = null, f115: List[Int] | Null = null, f116: BigInt | Null = null, f117: String | Null = null, f118: List[Int] | Null = null, f119: BigInt | Null = null,
  f120: String | Null = null, f121: List[Int] | Null = null, f122: BigInt | Null = null, f123: String | Null = null, f124: List[Int] | Null = null, f125: BigInt | Null = null,
  f126: String | Null = null, f127: List[Int] | Null = null, f128: BigInt | Null = null, f129: String | Null = null, f130: List[Int] | Null = null, f131: BigInt | Null = null,
  f132: String | Null = null, f133: List[Int] | Null = null, f134: BigInt | Null = null, f135: String | Null = null, f136: List[Int] | Null = null, f137: BigInt | Null = null,
  f138: String | Null = null, f139: List[Int] | Null = null, f140: BigInt | Null = null, f141: String | Null = null, f142: List[Int] | Null = null, f143: BigInt | Null = null
)

case class OptionalFields64(
  f0: Option[Int] = None, f1: Opt[Long] = Opt.empty, f2: String | Null = null, f3: Option[Boolean] = None,
  f4: Opt[String] = Opt.empty, f5: List[Int] | Null = null, f6: Option[Long] = None, f7: Opt[Double] = Opt.empty,
  f8: Array[Int] | Null = null, f9: Option[String] = None, f10: Opt[Int] = Opt.empty, f11: String | Null = null,
  f12: Option[Double] = None, f13: Opt[Boolean] = Opt.empty, f14: List[Int] | Null = null, f15: Option[Int] = None,
  f16: Opt[Long] = Opt.empty, f17: Array[Int] | Null = null, f18: Option[Boolean] = None, f19: Opt[String] = Opt.empty,
  f20: String | Null = null, f21: Option[Long] = None, f22: Opt[Double] = Opt.empty, f23: List[Int] | Null = null,
  f24: Option[String] = None, f25: Opt[Int] = Opt.empty, f26: Array[Int] | Null = null, f27: Option[Double] = None,
  f28: Opt[Boolean] = Opt.empty, f29: String | Null = null, f30: Option[Int] = None, f31: Opt[Long] = Opt.empty,
  f32: List[Int] | Null = null, f33: Option[Boolean] = None, f34: Opt[String] = Opt.empty, f35: Array[Int] | Null = null,
  f36: Option[Long] = None, f37: Opt[Double] = Opt.empty, f38: String | Null = null, f39: Option[String] = None,
  f40: Opt[Int] = Opt.empty, f41: List[Int] | Null = null, f42: Option[Double] = None, f43: Opt[Boolean] = Opt.empty,
  f44: Array[Int] | Null = null, f45: Option[Int] = None, f46: Opt[Long] = Opt.empty, f47: String | Null = null,
  f48: Option[Boolean] = None, f49: Opt[String] = Opt.empty, f50: List[Int] | Null = null, f51: Option[Long] = None,
  f52: Opt[Double] = Opt.empty, f53: Array[Int] | Null = null, f54: Option[String] = None, f55: Opt[Int] = Opt.empty,
  f56: String | Null = null, f57: Option[Double] = None, f58: Opt[Boolean] = Opt.empty, f59: List[Int] | Null = null,
  f60: Option[Int] = None, f61: Opt[Long] = Opt.empty, f62: Array[Int] | Null = null, f63: Option[Boolean] = None
)

case class OptionalFields65(
  f0: Option[Int] = None, f1: Opt[Long] = Opt.empty, f2: String | Null = null, f3: Option[Boolean] = None,
  f4: Opt[String] = Opt.empty, f5: List[Int] | Null = null, f6: Option[Long] = None, f7: Opt[Double] = Opt.empty,
  f8: Array[Int] | Null = null, f9: Option[String] = None, f10: Opt[Int] = Opt.empty, f11: String | Null = null,
  f12: Option[Double] = None, f13: Opt[Boolean] = Opt.empty, f14: List[Int] | Null = null, f15: Option[Int] = None,
  f16: Opt[Long] = Opt.empty, f17: Array[Int] | Null = null, f18: Option[Boolean] = None, f19: Opt[String] = Opt.empty,
  f20: String | Null = null, f21: Option[Long] = None, f22: Opt[Double] = Opt.empty, f23: List[Int] | Null = null,
  f24: Option[String] = None, f25: Opt[Int] = Opt.empty, f26: Array[Int] | Null = null, f27: Option[Double] = None,
  f28: Opt[Boolean] = Opt.empty, f29: String | Null = null, f30: Option[Int] = None, f31: Opt[Long] = Opt.empty,
  f32: List[Int] | Null = null, f33: Option[Boolean] = None, f34: Opt[String] = Opt.empty, f35: Array[Int] | Null = null,
  f36: Option[Long] = None, f37: Opt[Double] = Opt.empty, f38: String | Null = null, f39: Option[String] = None,
  f40: Opt[Int] = Opt.empty, f41: List[Int] | Null = null, f42: Option[Double] = None, f43: Opt[Boolean] = Opt.empty,
  f44: Array[Int] | Null = null, f45: Option[Int] = None, f46: Opt[Long] = Opt.empty, f47: String | Null = null,
  f48: Option[Boolean] = None, f49: Opt[String] = Opt.empty, f50: List[Int] | Null = null, f51: Option[Long] = None,
  f52: Opt[Double] = Opt.empty, f53: Array[Int] | Null = null, f54: Option[String] = None, f55: Opt[Int] = Opt.empty,
  f56: String | Null = null, f57: Option[Double] = None, f58: Opt[Boolean] = Opt.empty, f59: List[Int] | Null = null,
  f60: Option[Int] = None, f61: Opt[Long] = Opt.empty, f62: Array[Int] | Null = null, f63: Option[Boolean] = None,
  f64: Opt[String] = Opt.empty
)

case class NestedOptions65(
  oo: Option[Option[Int]], o: Option[Int], s: Option[Option[String]], n: Option[String],
  f0: Int = 0, f1: Int = 0, f2: Int = 0, f3: Int = 0, f4: Int = 0, f5: Int = 0,
  f6: Int = 0, f7: Int = 0, f8: Int = 0, f9: Int = 0, f10: Int = 0, f11: Int = 0,
  f12: Int = 0, f13: Int = 0, f14: Int = 0, f15: Int = 0, f16: Int = 0, f17: Int = 0,
  f18: Int = 0, f19: Int = 0, f20: Int = 0, f21: Int = 0, f22: Int = 0, f23: Int = 0,
  f24: Int = 0, f25: Int = 0, f26: Int = 0, f27: Int = 0, f28: Int = 0, f29: Int = 0,
  f30: Int = 0, f31: Int = 0, f32: Int = 0, f33: Int = 0, f34: Int = 0, f35: Int = 0,
  f36: Int = 0, f37: Int = 0, f38: Int = 0, f39: Int = 0, f40: Int = 0, f41: Int = 0,
  f42: Int = 0, f43: Int = 0, f44: Int = 0, f45: Int = 0, f46: Int = 0, f47: Int = 0,
  f48: Int = 0, f49: Int = 0, f50: Int = 0, f51: Int = 0, f52: Int = 0, f53: Int = 0,
  f54: Int = 0, f55: Int = 0, f56: Int = 0, f57: Int = 0, f58: Int = 0, f59: Int = 0,
  f60: Int = 0
)

class JsonCodecMakerWideClassJVMSpec extends VerifyingSpec {
  private def checkMethodSizes(codecs: JsonValueCodec[?]*): Unit = codecs.foreach { codec =>
    val (methodName, size) = TestUtils.maxMethodSize(codec.getClass)
    assert(size <= 8000, s"size of '$methodName' exceeds the HotSpot's limit for JIT compilation") // see `-XX:-DontCompileHugeMethods`
  }

  // Counts generated methods for decoding, encoding, and comparison
  private def methodNumber(codec: JsonValueCodec[?]): Int =
    codec.getClass.getDeclaredMethods.count(_.getName.matches("[deq]\\d+\\$.*"))

  "JsonCodecMaker.make generate codecs which" should {
    "serialize and deserialize case classes with more than 64 optional fields by methods which are small enough for JIT compilers" in {
      val json1 = """{"f0":1,"f1":2,"f2":3.5,"f3":true,"f4":"VVV","f143":false}"""
      val codec1 = make[OptFields144]
      val codec2 = make[OptFields144](CodecMakerConfig.withTransientNone(false))
      val obj1 = readFromString(json1)(using codec1)
      obj1.f4.get shouldBe "VVV"
      verifySerDeser(codec1, obj1, json1)
      readFromString(writeToString(obj1)(using codec2))(using codec2) shouldBe obj1
      verifyDeserError(codec1, """{"f1":-9223372036854775808}""", "illegal value, offset: 0x00000019")
      val codec3 = make[OptDefaults144]
      val codec4 = make[OptDefaults144](CodecMakerConfig.withTransientNone(false))
      val codec5 = make[OptDefaults144](CodecMakerConfig.withTransientDefault(false).withTransientNone(false))
      val obj3 = OptDefaults144(f0 = Opt(1), f1 = Opt(2L), f2 = Opt(3.5), f3 = Opt(true), f4 = Opt("VVV"), f143 = Opt(false))
      verifySerDeser(codec3, obj3, json1)
      verifySerDeser(codec4, obj3, json1)
      readFromString(writeToString(obj3)(using codec5))(using codec5) shouldBe obj3
      val json6 = """{"f0":"VVV","f1":[1],"f2":2}"""
      val codec6 = make[NullableFields144](CodecMakerConfig.withTransientNull(true))
      val codec7 = make[NullableFields144]
      val codec8 = make[NullableDefaults144]
      val obj6 = readFromString(json6)(using codec6)
      obj6.f1 shouldBe List(1)
      verifySerDeser(codec6, obj6, json6)
      readFromString(writeToString(obj6)(using codec7))(using codec7) shouldBe obj6
      verifySerDeser(codec8, NullableDefaults144(f0 = "VVV", f1 = List(1), f2 = BigInt(2)), json6)
      checkMethodSizes(codec1, codec2, codec3, codec4, codec5, codec6, codec7, codec8)
    }
    "serialize and deserialize optional fields without own methods for case classes with up to 64 fields" in {
      case class Few(a: Option[Int], b: Opt[Int], c: String | Null, d: Opt[Long] = Opt.empty)

      val codec1 = make[Few](CodecMakerConfig.withTransientNone(false).withTransientNull(false))
      verifySerDeser(codec1, Few(None, Opt(1), null, Opt(2L)), """{"a":null,"b":1,"c":null,"d":2}""")
      verifySerDeser(codec1, Few(Some(1), Opt.empty, "VVV"), """{"a":1,"b":null,"c":"VVV"}""")
      methodNumber(codec1) shouldBe 2
      val codec2 = make[OptionalFields64](CodecMakerConfig.withTransientDefault(false).withTransientNone(false))
      val codec3 = make[OptionalFields65](CodecMakerConfig.withTransientDefault(false).withTransientNone(false))
      readFromString(writeToString(OptionalFields64(f0 = Some(1), f1 = Opt(2L), f2 = "VVV"))(using codec2))(using codec2) shouldBe
        OptionalFields64(f0 = Some(1), f1 = Opt(2L), f2 = "VVV")
      readFromString(writeToString(OptionalFields65(f0 = Some(1), f1 = Opt(2L), f2 = "VVV"))(using codec3))(using codec3) shouldBe
        OptionalFields65(f0 = Some(1), f1 = Opt(2L), f2 = "VVV")
      methodNumber(codec2) should be < methodNumber(codec3)
      methodNumber(codec2) shouldBe 6 // for the class, lists, and arrays
    }
    "serialize and deserialize nested options of case classes with more than 64 fields" in {
      val codec1 = make[NestedOptions65]
      verifySerDeser(codec1, NestedOptions65(Some(Some(1)), Some(2), Some(Some("VVV")), Some("WWW")),
        """{"oo":{"type":"Some","value":1},"o":2,"s":{"type":"Some","value":"VVV"},"n":"WWW"}""")
      verifySerDeser(codec1, NestedOptions65(Some(None), None, None, Some("WWW")), """{"oo":{"type":"None"},"n":"WWW"}""")
      val codec2 = make[NestedOptions65](CodecMakerConfig.withSkipNestedOptionValues(true).withDistinguishNullAndMissingNestedOptions(true))
      verifySerDeser(codec2, NestedOptions65(Some(None), Some(2), Some(Some("VVV")), None), """{"oo":null,"o":2,"s":"VVV"}""")
    }
  }
}
