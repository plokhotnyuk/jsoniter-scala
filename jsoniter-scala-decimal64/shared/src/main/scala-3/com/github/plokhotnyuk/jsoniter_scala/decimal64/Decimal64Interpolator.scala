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

package com.github.plokhotnyuk.jsoniter_scala.decimal64

import scala.quoted._

extension (inline sc: StringContext)
  /**
    * Formats in the same way as the standard `f` interpolator, but also supports [[Decimal64]] values, like
    * `d64"total: $x%,.2f"`. Formats are parsed and checked in compile time.
    *
    * [[Decimal64]] values, including values of its subtypes and opaque types like `opaque type Price = Decimal64`, are printed by
    * the `show` method when they have no format specifiers. Supported conversions for them are `%s`, `%f`, `%e`, and `%g` with
    * flags, width, and precision (up to 291) as for `java.math.BigDecimal`: digits are rounded half up, the default
    * locale is used. Non-finite values are printed as for `Double`.
    *
    * Exponents of `%e` and `%g` have 2 digits at least, while `String.format` can print one digit for `java.math.BigDecimal`
    * values, like `1.234567891e+9` for `%.9e`. Locales with other digits than ASCII ones are formatted by `String.format`, so its
    * form of exponents is kept for them.
    *
    * Unsupported format specifiers and indexes of arguments aren't compiled. Also, arguments aren't compiled if bits can be
    * printed for them: types with [[Decimal64]] in type parameters, like `List[Decimal64]` or `Opt[Decimal64]`, and collections
    * that extend them.
    * That isn't checked for `Any`, unbounded type parameters, and fields of case classes.
    */
  inline def d64(inline args: Any*): String = ${ Decimal64Interpolator.format('sc, 'args) }

/** Is called by the compiler for `d64"..."` literals, use them instead. */
object Decimal64Interpolator {
  // The exclusive limit of widths and precisions. Numbers with up to 16 digits before the decimal point that are printed by `%f`
  // have less than 308 digits, so can be parsed to `BigDecimal` with the default limit of `JsonReader`
  private val sizeLimit = Decimal64Formatter.SizeLimit

  /** Generates code that formats arguments, and reports unsupported format specifiers as compilation errors. */
  def format(sc: Expr[StringContext], args: Expr[Seq[Any]])(using Quotes): Expr[String] = {
    import quotes.reflect._

    val decimal64Tpe = TypeRepr.of[Decimal64]
    val decimal64Symbol = decimal64Tpe.dealias.typeSymbol // is the same for all units
    val stringTpe = TypeRepr.of[String]
    val anyTpe = TypeRepr.of[Any]
    val nothingTpe = TypeRepr.of[Nothing]
    val collectionSymbols = List(Symbol.requiredClass("scala.collection.IterableOnce"), Symbol.requiredClass("java.lang.Iterable"),
      Symbol.requiredClass("java.util.Map"))
    val text = new java.lang.StringBuilder // not added yet text between arguments
    var result: Option[Expr[String]] = None

    // Returns the type that is hidden by an opaque one, or the upper bound of a type parameter or an abstract type
    def underlyingType(tpe: TypeRepr): Option[TypeRepr] = tpe.dealias match {
      case t: TypeRef if !t.typeSymbol.isClassDef => Some(t.translucentSuperType)
      case AppliedType(t: TypeRef, tpes) if !t.typeSymbol.isClassDef => Some(t.translucentSuperType.appliedTo(tpes))
      case _ => None
    }

    // Supports numbers with units, subtypes and opaque types of `Decimal64`, and types that are bounded by them. Other types with
    // `Decimal64` in type parameters, like `Opt[Decimal64]`, aren't numbers even if they are hidden by opaque types, `depth` limits
    // checking of type parameters of recursive types
    def isDecimal64(tpe: TypeRepr, depth: Int = 10): Boolean = !(tpe <:< nothingTpe) && (tpe <:< decimal64Tpe || (tpe.dealias match {
      case AndType(l, r) => isDecimal64(l, depth) || isDecimal64(r, depth)
      case AppliedType(t, _) if t.typeSymbol == decimal64Symbol => true
      case AppliedType(_, tpes) if depth > 0 && tpes.exists(isDecimal64(_, depth - 1)) => false
      case _ => underlyingType(tpe).exists(isDecimal64(_, depth))
    }))

    // Checks if bits would be printed for values of the type, `depth` limits checking of recursive types
    def hasBits(tpe: TypeRepr, depth: Int): Boolean = isDecimal64(tpe) || isNested(tpe, depth)

    def isNested(tpe: TypeRepr, depth: Int = 10): Boolean = depth > 0 && {
      underlyingType(tpe).exists(hasBits(_, depth - 1)) || (tpe.dealias match {
        case AppliedType(_, tpes) if tpes.exists(hasBits(_, depth - 1)) => true
        case AndType(l, r) => hasBits(l, depth - 1) || hasBits(r, depth - 1)
        case OrType(l, r) => hasBits(l, depth - 1) || hasBits(r, depth - 1)
        case TypeBounds(_, hi) => hasBits(hi, depth - 1)
        case Refinement(parent, _, _) => hasBits(parent, depth - 1)
        case AnnotatedType(underlying, _) => hasBits(underlying, depth - 1)
        case t => collectionSymbols.exists { s => // is for classes that extend collections
          t.baseClasses.contains(s) && (t.baseType(s) match {
            case AppliedType(_, tpes) => tpes.exists(hasBits(_, depth - 1))
            case _ => false
          })
        }
      })
    }

    def addText(): Unit = if (text.length > 0) {
      val s = Expr(text.toString)
      text.setLength(0)
      result = Some(result.fold(s)(x => '{ $x + $s }))
    }

    def addString(s: Expr[String]): Unit = { // should not be null
      addText()
      result = Some(result.fold(s)(x => '{ $x + $s }))
    }

    def addAny(arg: Expr[Any]): Unit = arg.asTerm.underlyingArgument match {
      case Literal(StringConstant(s)) => text.append(s)
      case Literal(IntConstant(x)) => text.append(x)
      case Literal(LongConstant(x)) => text.append(x)
      case Literal(CharConstant(x)) => text.append(x)
      case Literal(BooleanConstant(x)) => text.append(x)
      case _ =>
        addText()
        val x = result.getOrElse(Expr(""))
        result = Some('{ $x + $arg })
    }

    // The `f` interpolator requires literals in the tree of `StringContext`, so quotes cannot be used here
    def addFormatted(arg: Expr[Any], spec: String): Unit = {
      def varargs(tpe: TypeRepr, terms: List[Term]): Term =
        Typed(Repeated(terms, Inferred(tpe)), Inferred(AppliedType(defn.RepeatedParamClass.typeRef, List(tpe))))

      val literals = varargs(stringTpe, List(Literal(StringConstant("")), Literal(StringConstant(spec))))
      val stringContext = Apply(Select.unique(Ref(Symbol.requiredModule("scala.StringContext")), "apply"), List(literals))
      val formatter = Select.unique(stringContext, "f").appliedToType(anyTpe)
      addString(Apply(formatter, List(varargs(anyTpe, List(arg.asTerm)))).asExprOf[String])
    }

    def addDecimal64(x: Expr[Decimal64], spec: String, arg: Expr[Any]): Unit = {
      val conversion = spec.last
      if ("sSfeEgG".indexOf(conversion) < 0) {
        report.errorAndAbort(s"unsupported conversion for Decimal64: '$spec', use one of: s, f, e, g", arg)
      }
      val isString = conversion == 's' || conversion == 'S'
      var flags = 0
      if (conversion < 'a') flags = Decimal64Formatter.UpperCase
      var pos = 1
      var flag = "-#+ 0,(".indexOf(spec.charAt(pos))
      while (flag >= 0) {
        flags |= 1 << flag
        pos += 1
        flag = "-#+ 0,(".indexOf(spec.charAt(pos))
      }

      def size(): Int = {
        var n = 0
        while (spec.charAt(pos) >= '0' && spec.charAt(pos) <= '9') {
          n = n * 10 + (spec.charAt(pos) - '0')
          if (n >= sizeLimit) report.errorAndAbort(s"width and precision should be less than $sizeLimit: '$spec'", arg)
          pos += 1
        }
        n
      }

      val width = size()
      var precision = -1
      if (spec.charAt(pos) == '.') {
        pos += 1
        precision = size()
      } else if (!isString) precision = 6
      try String.format(spec, if (isString) "" else java.math.BigDecimal.ONE) // is fast for the checked width and precision
      catch {
        case ex: java.util.IllegalFormatException =>
          report.errorAndAbort(s"illegal format specifier: '$spec', ${ex.getMessage}", arg)
      }
      if (isString) {
        if (flags == 0 && width == 0 && precision < 0) addString('{ Decimal64.show($x) })
        else {
          addString('{
            Decimal64Formatter.formatString($x, ${ Expr(flags) }, ${ Expr(width) }, ${ Expr(precision) })
          })
        }
      } else if (conversion == 'f' && flags == 0 && width == 0) {
        addString('{ Decimal64Formatter.formatFixed($x, ${ Expr(precision) }, ${ Expr(spec) }) })
      } else if (conversion == 'e' || conversion == 'E') {
        addString('{
          Decimal64Formatter.formatScientific($x, ${ Expr(flags) }, ${ Expr(width) }, ${ Expr(precision) }, ${ Expr(spec) })
        })
      } else {
        addString('{
          Decimal64Formatter.format($x, ${ Expr(conversion.toLower) }, ${ Expr(flags) }, ${ Expr(width) },
            ${ Expr(precision) }, ${ Expr(spec) })
        })
      }
    }

    // Returns the length of the format specifier at the beginning of the text or 0 if it is missing
    def specifierLength(part: String, arg: Expr[Any]): Int =
      if (!part.startsWith("%") || part.startsWith("%%") || part.startsWith("%n")) 0
      else {
        var i = 1
        while (i < part.length && "-#+ 0,(.123456789".indexOf(part.charAt(i)) >= 0) i += 1
        if (i < part.length && (part.charAt(i) == 't' || part.charAt(i) == 'T')) i += 1 // has 2 letters
        if (i >= part.length || !Character.isLetter(part.charAt(i))) report.errorAndAbort("illegal format specifier", arg)
        i + 1
      }

    // Adds the text after the format specifier
    def addPart(part: String, from: Int): Unit = {
      val s =
        try StringContext.processEscapes(part.substring(from))
        catch {
          case ex: IllegalArgumentException => report.errorAndAbort(ex.getMessage, sc)
        }
      var i = 0
      while (i < s.length) {
        val ch = s.charAt(i)
        if (ch == '%') {
          i += 1
          if (i < s.length && s.charAt(i) == '%') text.append('%')
          else if (i < s.length && s.charAt(i) == 'n') addString('{ System.lineSeparator() })
          else report.errorAndAbort("format specifiers should follow arguments, use '%%' to print '%'", sc)
        } else text.append(ch)
        i += 1
      }
    }

    val parts = sc match {
      case '{ StringContext(${ Varargs(Exprs(xs)) }*) } => xs
      case _ => report.errorAndAbort("only string literals are supported", sc)
    }
    val exprs = args match {
      case Varargs(xs) => xs
      case _ => report.errorAndAbort("only a list of arguments is supported", args)
    }
    if (exprs.size < parts.size - 1) report.errorAndAbort("too few arguments for interpolated string", sc)
    if (exprs.size > parts.size - 1) report.errorAndAbort("too many arguments for interpolated string", sc)
    addPart(parts.head, 0)
    val it = parts.iterator.drop(1)
    exprs.foreach { arg =>
      val part = it.next()
      val from = specifierLength(part, arg)
      val spec = part.substring(0, from)
      val tpe = arg.asTerm.tpe.widen
      if (isDecimal64(tpe)) {
        addDecimal64('{ $arg.asInstanceOf[Decimal64] }, if (from == 0) "%s" else spec, arg)
      } else if (isNested(tpe)) {
        report.errorAndAbort(s"bits of Decimal64 can be printed for ${tpe.show}, convert its values by `show`", arg)
      } else if (from == 0) addAny(arg)
      else addFormatted(arg, spec)
      addPart(part, from)
    }
    addText()
    result.getOrElse(Expr(""))
  }
}
