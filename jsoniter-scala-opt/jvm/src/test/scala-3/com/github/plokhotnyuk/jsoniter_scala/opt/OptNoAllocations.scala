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

package com.github.plokhotnyuk.jsoniter_scala.opt

import OptSpec._

// Uses all methods of `Opt` that should be compiled without boxing, creation of functions, and other allocations
class OptNoAllocations(i: Opt[Int], l: Opt[Long], d: Opt[Double], f: Opt[Float], b: Opt[Byte], s: Opt[Short], c: Opt[Char],
                 z: Opt[Boolean], r: Opt[String], o: Opt[Score], u: Opt[Id], a: Opt[IArray[Int]], g: Opt[Dog], n: Opt[Animal]) {
  def m_isDefined = i.isDefined & l.isDefined & d.isDefined & f.isDefined & b.isDefined & s.isDefined & c.isDefined & z.isDefined & r.isDefined & o.isDefined & u.isDefined & a.isDefined
  def m_isEmpty = i.isEmpty & l.isEmpty & d.isEmpty & f.isEmpty & b.isEmpty & s.isEmpty & c.isEmpty & z.isEmpty & r.isEmpty & o.isEmpty & u.isEmpty & a.isEmpty
  def m_nonEmpty = i.nonEmpty & l.nonEmpty & d.nonEmpty & f.nonEmpty & b.nonEmpty & s.nonEmpty & c.nonEmpty & z.nonEmpty & r.nonEmpty & o.nonEmpty & u.nonEmpty & a.nonEmpty
  def m_knownSize = i.knownSize + l.knownSize + d.knownSize + f.knownSize + b.knownSize + s.knownSize + c.knownSize + z.knownSize + r.knownSize + o.knownSize + u.knownSize + a.knownSize
  def m_eq(x: OptNoAllocations) = i === x.get_i & l === x.get_l & d === x.get_d & f === x.get_f & b === x.get_b & s === x.get_s & c === x.get_c & z === x.get_z & r === x.get_r & o === x.get_o & u === x.get_u & a === x.get_a
  def m_ne(x: OptNoAllocations) = i =!= x.get_i & l =!= x.get_l & d =!= x.get_d & f =!= x.get_f & b =!= x.get_b & s =!= x.get_s & c =!= x.get_c & z =!= x.get_z & r =!= x.get_r & o =!= x.get_o & u =!= x.get_u & a =!= x.get_a
  def get_i = i; def get_l = l; def get_d = d; def get_f = f; def get_b = b; def get_s = s; def get_c = c; def get_z = z; def get_r = r; def get_o = o; def get_u = u; def get_a = a
  def m_get_i: Int = i.get; def m_get_l: Long = l.get; def m_get_d: Double = d.get; def m_get_f: Float = f.get; def m_get_b: Byte = b.get; def m_get_s: Short = s.get
  def m_get_c: Char = c.get; def m_get_z: Boolean = z.get; def m_get_r: String = r.get; def m_get_o: Score = o.get; def m_get_u: Id = u.get; def m_get_a: IArray[Int] = a.get
  def m_unsafeGet_i: Int = i.unsafeGet; def m_unsafeGet_l: Long = l.unsafeGet; def m_unsafeGet_d: Double = d.unsafeGet; def m_unsafeGet_z: Boolean = z.unsafeGet; def m_unsafeGet_u: Id = u.unsafeGet
  def m_getOrElse_i: Int = i.getOrElse(1); def m_getOrElse_l: Long = l.getOrElse(1); def m_getOrElse_d: Double = d.getOrElse(1.0); def m_getOrElse_f: Float = f.getOrElse(1f)
  def m_getOrElse_b: Byte = b.getOrElse(1); def m_getOrElse_s: Short = s.getOrElse(1); def m_getOrElse_c: Char = c.getOrElse('a'); def m_getOrElse_z: Boolean = z.getOrElse(true)
  def m_getOrElse_r: String = r.getOrElse(""); def m_getOrElse_o: Score = o.getOrElse(score(1)); def m_getOrElse_u: Id = u.getOrElse(id(1L)); def m_getOrElse_a: IArray[Int] = a.getOrElse(null.asInstanceOf[IArray[Int]])
  def m_getOrElse_w: Animal = g.getOrElse(n.get)
  def m_orNull: String = r.orNull
  def m_orElse_i = i.orElse(Opt(1)); def m_orElse_l = l.orElse(Opt.empty); def m_orElse_d = d.orElse(d); def m_orElse_f = f.orElse(f); def m_orElse_b = b.orElse(b); def m_orElse_s = s.orElse(s)
  def m_orElse_c = c.orElse(c); def m_orElse_z = z.orElse(Opt(true)); def m_orElse_r = r.orElse(Opt("")); def m_orElse_o = o.orElse(o); def m_orElse_u = u.orElse(u); def m_orElse_a = a.orElse(a)
  def m_orElse_w: Opt[Animal] = g.orElse(n); def m_orElse_w2: Opt[Int] = o.orElse(i)
  def m_fold = i.fold(0)(_ + 1) + l.fold(0L)(_ + 1) + d.fold(0.0)(_ + 1) + f.fold(0f)(_ + 1) + b.fold(0)(_ + 1) + s.fold(0)(_ + 1) + c.fold(0)(_ + 1) + z.fold(0)(x => if (x) 1 else 2) + r.fold(0)(_.length) + o.fold(0)(_ + 1) + u.fold(0)(x => if (x == id(1L)) 1 else 2) + a.fold(0)(_.length)
  def m_map_i = i.map(_ + 1); def m_map_l = l.map(_ + 1); def m_map_d = d.map(_ + 1); def m_map_f = f.map(_ + 1); def m_map_b = b.map(x => (x + 1).toByte); def m_map_s = s.map(x => (x + 1).toShort)
  def m_map_c = c.map(x => (x + 1).toChar); def m_map_z = z.map(!_); def m_map_r = r.map(_.trim); def m_map_o = o.map(_ + 1); def m_map_u = u.map(x => x); def m_map_a = a.map(_.length); def m_map_x = i.map(_.toLong); def m_map_y = r.map(_.length); def m_map_v = i.map(_ > 0)
  def m_flatMap_i = i.flatMap(x => l.map(_ + x)); def m_flatMap_z = z.flatMap(x => d.filter(_ > 0 == x)); def m_flatMap_r = r.flatMap(x => c.map(_ => x)); def m_flatMap_u = u.flatMap(_ => a)
  def m_filter_i = i.filter(_ > 0); def m_filter_l = l.filter(_ > 0); def m_filter_d = d.filter(_ > 0); def m_filter_f = f.filter(_ > 0); def m_filter_b = b.filter(_ > 0); def m_filter_s = s.filter(_ > 0)
  def m_filter_c = c.filter(_ > 0); def m_filter_z = z.filter(x => x); def m_filter_r = r.filter(_.isEmpty); def m_filter_o = o.filter(_ > 0); def m_filter_u = u.filter(_ == id(1L)); def m_filter_a = a.filter(_.length > 0)
  def m_filterNot_i = i.filterNot(_ > 0); def m_filterNot_z = z.filterNot(x => x); def m_filterNot_r = r.filterNot(_.isEmpty); def m_filterNot_d = d.filterNot(_ > 0); def m_filterNot_u = u.filterNot(_ == id(1L))
  def m_for = for (x <- i if x > 0; y <- l if y > x) yield x + y
  def m_exists = i.exists(_ > 0) & l.exists(_ > 0) & d.exists(_ > 0) & f.exists(_ > 0) & b.exists(_ > 0) & s.exists(_ > 0) & c.exists(_ > 0) & z.exists(x => x) & r.exists(_.isEmpty) & o.exists(_ > 0) & u.exists(_ == id(1L)) & a.exists(_.length > 0)
  def m_forall = i.forall(_ > 0) & l.forall(_ > 0) & d.forall(_ > 0) & f.forall(_ > 0) & b.forall(_ > 0) & s.forall(_ > 0) & c.forall(_ > 0) & z.forall(x => x) & r.forall(_.isEmpty) & o.forall(_ > 0) & u.forall(_ == id(1L)) & a.forall(_.length > 0)
  def m_contains(x: OptNoAllocations) = i.contains(1) & l.contains(1L) & d.contains(1.0) & f.contains(1f) & b.contains(1: Byte) & s.contains(1: Short) & c.contains('a') & z.contains(true) & r.contains("") & o.contains(score(1)) & u.contains(id(1L)) & a.contains(x.m_get_a) & g.contains(x.m_getOrElse_w)
  def m_contains_v(x: OptNoAllocations) = i.contains(x.m_get_i) & l.contains(x.m_get_l) & d.contains(x.m_get_d) & z.contains(x.m_get_z) & u.contains(x.m_get_u) & o.contains(x.m_get_o)
  def m_foreach(sb: java.lang.StringBuilder) = { i.foreach(sb.append(_)); l.foreach(sb.append(_)); d.foreach(sb.append(_)); f.foreach(sb.append(_)); b.foreach(x => sb.append(x.toInt)); s.foreach(x => sb.append(x.toInt)); c.foreach(sb.append(_)); z.foreach(sb.append(_)); r.foreach(sb.append(_)); o.foreach(sb.append(_)); a.foreach(x => sb.append(x.length)) }
  def m_collect_i = i.collect { case 1 => 2; case x if x > 5 => x }; def m_collect_l = l.collect { case 1L => 2.0 }; def m_collect_d = d.collect { case x if x > 0 => x.toFloat }
  def m_collect_z = z.collect { case true => 1 }; def m_collect_r = r.collect { case "a" => 'a'; case x if x.isEmpty => 'b' }; def m_collect_c = c.collect { case 'a' => true }
  def m_collect_o = o.collect { case x if x > 0 => x }; def m_collect_u = u.collect { case x if x == id(1L) => x }; def m_collect_a = a.collect { case x if x.length > 0 => x }
  def m_collect_f = i.collect(y => y % 2 match { case 0 => y }); def m_collect_s = r.collect(_.length match { case 3 => "three"; case n if n > 3 => "many" })
  def m_collect_p = l.collect(y => y match { case _ if y > 0L => y + 1 }); def m_collect_b = z.collect(y => !y match { case false => y })
  def m_collect_g = n.collect { case Dog(x) => x; case c: Cat => c.name }
  def m_when(x: Boolean) = Opt.when(x)(1); def m_unless(x: Boolean) = Opt.unless(x)(1.0); def m_when_z(x: Boolean) = Opt.when(x)(x); def m_when_r(x: Boolean) = Opt.unless(x)("")
  def m_fromOption(x: Option[String]) = Opt.fromOption(x)
  def m_unchecked(x: Int, y: Boolean, w: Long) = Opt.unchecked(x).isDefined & Opt.unchecked(y).isDefined & Opt.unchecked(w).isDefined
  def m_empty = Opt.empty[Int].isEmpty & Opt.empty[Boolean].isEmpty & Opt.empty[Id].isEmpty & Opt.empty[String].isEmpty & Opt.empty[IArray[Int]].isEmpty
}
