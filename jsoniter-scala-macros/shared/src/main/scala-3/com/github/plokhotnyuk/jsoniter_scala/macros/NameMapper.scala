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

import java.lang.reflect.InvocationTargetException
import scala.annotation.tailrec
import scala.quoted._
import scala.reflect.NameTransformer
import scala.runtime.BoxesRunTime
import scala.util.control.NonFatal

private[macros] sealed trait NameMapper:
  def apply(input: String)(using Quotes): Option[String]

private[macros] class PartialFunctionWrapper(fun: PartialFunction[String, String]) extends NameMapper:
  def this(f: Function[String, String]) = this { case x => f(x) }

  def apply(input: String)(using Quotes): Option[String] = fun.lift(input)

private[macros] class ExprPartialFunctionWrapper(fun: Expr[PartialFunction[String, String]]) extends NameMapper:
  def apply(input: String)(using Quotes): Option[String] = CompileTimeEval.evalApplyString(fun, input)

private[macros] case class FromExprException(name: String, expr: Expr[Any]) extends RuntimeException

private[macros] object NameMapper {
  given Conversion[PartialFunction[String, String], NameMapper] with
    inline def apply(pf: PartialFunction[String, String]) = PartialFunctionWrapper(pf)

  given Conversion[Function[String, String], NameMapper] with
    inline def apply(f: Function[String, String]) = PartialFunctionWrapper(f)

  given FromExpr[NameMapper] with {
    def unapply(x: Expr[NameMapper])(using Quotes): Option[NameMapper] = {
      import quotes.reflect._

      if (x.asTerm.tpe <:< TypeRepr.of[PartialFunctionWrapper]) {
        PartialFunctionWrapper.toExprWrapper(x.asExprOf[PartialFunctionWrapper])
      } else if (x.asTerm.tpe <:< TypeRepr.of[ExprPartialFunctionWrapper]) {
        throw new FromExprException("Double application of FromExpr ", x)
      } else throw new FromExprException("FieldNameMapper", x)
    }
  }
}

private[macros] object PartialFunctionWrapper {
  def toExprWrapper(x: Expr[PartialFunctionWrapper])(using Quotes): Option[ExprPartialFunctionWrapper] = x match
    case '{ PartialFunctionWrapper($fun: PartialFunction[String, String]) } => Some(ExprPartialFunctionWrapper(fun))
    case _ => throw new FromExprException("FieldNameExpr", x)
}

private[macros] object CompileTimeEval {
  case class CompileTimeEvalException(message: String, expr: Expr[Any], reason: Throwable = null)
    extends RuntimeException(message, reason)

  def evalApplyString(fun: Expr[PartialFunction[String, String]], input: String)(using Quotes): Option[String] =
    new QuoteScope().evalApplyString(fun, input)

  def evalExpr[T: Type](expr: Expr[T])(using Quotes): Expr[T] = new QuoteScope().evalExpr(expr)

  // A result of functions for arguments which don't match any of their cases
  private object NotMatched

  // Evaluates expressions using JVM values: primitives are boxed, and instances of value classes are replaced by their
  // values. Other values, including functions, are the same as in runtime, so methods of compiled classes are called for
  // them by reflection
  class QuoteScope(using Quotes) {
    import quotes.reflect._

    // Values are evaluated on the first access, because the compiler can define values that aren't used
    private class Binding(value: => AnyRef) {
      lazy val get: AnyRef = value
    }

    private type Env = Map[Symbol, Binding]

    private class EvaluatedFunction(eval: AnyRef => AnyRef) extends PartialFunction[AnyRef, AnyRef] {
      override def isDefinedAt(x: AnyRef): Boolean = eval(x) ne NotMatched

      override def apply(x: AnyRef): AnyRef = applyOrElse(x, (x: AnyRef) => throw new MatchError(x))

      override def applyOrElse[A <: AnyRef, B >: AnyRef](x: A, default: A => B): B =
        val r = eval(x)
        if (r eq NotMatched) default(x)
        else r
    }

    def evalApplyString(fun: Expr[PartialFunction[String, String]], input: String): Option[String] =
      val term = fun.asTerm
      val result =
        try {
          eval(term, Map.empty) match
            case f: PartialFunction[String, Any] @unchecked => f.applyOrElse(input, _ => null)
            case f: Function[String, Any] @unchecked => f(input)
            case _ => fail(s"PartialFunction[String, String] or Function[String, String] is required, we have ${term.tpe.show}", term)
        } catch {
          case ex: CompileTimeEvalException => throw ex
          case NonFatal(ex) => fail(s"Can't apply the function to \"$input\": $ex", term, ex)
        }
      result match
        case null => None
        case s: String => new Some(s)
        case x => fail(s"The function should return a string for \"$input\", we have $x", term)

    def evalExpr[T: Type](expr: Expr[T]): Expr[T] =
      val term = expr.asTerm
      constant(eval(term, Map.empty)).fold(fail(s"Expected a primitive or string value of ${term.show}", term))(Literal(_).asExprOf[T])

    private def fail(msg: String, term: Term, cause: Throwable = null): Nothing =
      throw new CompileTimeEvalException(msg, term.asExpr, cause)

    private def unsupported(term: Term): Nothing =
      fail(s"Unsupported expression '${term.show}'. Please consider moving it to a method of an object that is compiled in a " +
        "separated submodule of the project.", term)

    // `isLast` is `true` for expressions with a result of the function, so when none of their cases matches, then the
    // function isn't defined for its argument
    private def eval(term: Term, env: Env, isLast: Boolean = false): AnyRef = term match
      case Inlined(_, definitions, x) => eval(x, define(term, definitions, env), isLast)
      case Lambda(params, body) => evalLambda(term, params.map(_.symbol), body, env)
      case Block(statements, x) => eval(x, define(term, statements, env), isLast)
      case Typed(x, _) => eval(x, env, isLast)
      case Repeated(xs, _) => xs.map(eval(_, env))
      case If(condition, x, y) =>
        if (evalBoolean(condition, env)) eval(x, env, isLast)
        else eval(y, env, isLast)
      case Match(x, cases) =>
        val value = eval(x, env)
        val it = cases.iterator
        while (it.hasNext) {
          val caseDef = it.next()
          matchPattern(term, caseDef.pattern, value, env).filter(env => caseDef.guard.forall(evalBoolean(_, env))) match
            case Some(env) => return eval(caseDef.rhs, env, isLast)
            case _ =>
        }
        if (isLast) NotMatched
        else fail(s"None of cases matches $value", term)
      case _ => term.tpe.widenTermRefByName match
        case ConstantType(ClassOfConstant(_)) => unsupported(term)
        case ConstantType(x) => x.value.asInstanceOf[AnyRef]
        case _ => evalCall(term, term, Nil, env)

    private def evalBoolean(term: Term, env: Env): Boolean = eval(term, env).asInstanceOf[java.lang.Boolean].booleanValue

    private def evalLambda(term: Term, params: List[Symbol], body: Term, env: Env): AnyRef = params match
      case Nil => () => eval(body, env)
      case x :: Nil => new EvaluatedFunction(v => eval(body, env.updated(x, new Binding(v)), isLast = true))
      case x1 :: x2 :: Nil => (v1: AnyRef, v2: AnyRef) =>
        eval(body, env.updated(x1, new Binding(v1)).updated(x2, new Binding(v2)))
      case _ => unsupported(term)

    private def define(term: Term, statements: List[Statement], env: Env): Env = statements.foldLeft(env) { (env, statement) =>
      statement match
        case valDef@ValDef(_, _, Some(x)) if !valDef.symbol.flags.is(Flags.Mutable) =>
          env.updated(valDef.symbol, new Binding(eval(x, env)))
        case _: Import | _: Export => env
        case _ => unsupported(term)
    }

    private def matchPattern(term: Term, pattern: Tree, value: AnyRef, env: Env): Option[Env] = pattern match
      case Bind(_, x) => matchPattern(term, x, value, env).map(_.updated(pattern.symbol, new Binding(value)))
      case Alternatives(xs) => xs.iterator.map(matchPattern(term, _, value, env)).collectFirst { case Some(env) => env }
      case Wildcard() => new Some(env)
      case TypedOrTest(x, tpt) =>
        if ((value ne null) && constant(value).exists(ConstantType(_) <:< tpt.tpe)) matchPattern(term, x, value, env)
        else None
      case x: Term =>
        if (BoxesRunTime.equals(eval(x, env), value)) new Some(env)
        else None
      case _ => unsupported(term)

    // Collects arguments of all parameter lists, because they are parameters of the same method in JVM
    @tailrec
    private def evalCall(term: Term, fun: Term, args: List[Binding], env: Env): AnyRef = fun match
      case Apply(x, xs) =>
        val areByName = x.tpe.widen match
          case MethodType(_, tpes, _) => tpes.map { case _: ByNameType => true; case _ => false }
          case _ => xs.map(_ => false)
        evalCall(term, x, xs.zip(areByName).map { (x, isByName) =>
          if (isByName) new Binding(() => eval(x, env))
          else new Binding(eval(x, env))
        } ::: args, env)
      case TypeApply(x, _) => evalCall(term, x, args, env)
      case Inlined(_, definitions, x) => evalCall(term, x, args, define(term, definitions, env))
      case Select(x, _) =>
        val symbol = fun.symbol
        if (isModule(symbol)) module(term, symbol.moduleClass)
        else if (symbol.flags.is(Flags.JavaDefined) && isModule(x.symbol)) { // a static method or field
          callMethod(term, symbol, classOf(term, x.symbol.moduleClass), null, args.map(_.get))
        } else callMember(term, symbol, x, args, env)
      case _: Ident | _: This =>
        val symbol = fun.symbol
        env.get(symbol) match
          case Some(x) if args.isEmpty => x.get
          case _ =>
            if (isModule(symbol)) module(term, symbol.moduleClass)
            else fun.tpe match
              case TermRef(prefix, _) if isModule(prefix.typeSymbol) => // imported or defined in the enclosing object
                val x = module(term, prefix.typeSymbol)
                callMethod(term, symbol, x.getClass, x, args.map(_.get))
              case _ => unsupported(term)
      case _ => unsupported(term)

    private def callMember(term: Term, symbol: Symbol, qualifier: Term, args: List[Binding], env: Env): AnyRef =
      val name = symbol.name
      val owner = symbol.owner
      val x = eval(qualifier, env)
      if (owner == stringContextSymbol && (name == "s" || name == "raw")) { // they are not compiled to methods
        val process: String => String =
          if (name == "s") StringContext.processEscapes
          else identity
        StringContext.standardInterpolator(process, args.head.get.asInstanceOf[Seq[Any]], x.asInstanceOf[StringContext].parts)
      } else if (owner == defn.AnyClass || owner == defn.ObjectClass || owner == defn.StringClass || isPrimitive(owner)) {
        evalOperator(name, x, args).getOrElse(callMethod(term, symbol, x.getClass, x, args.map(_.get)))
      } else {
        val valueClass = qualifier.tpe.widen.dealias.typeSymbol
        if (valueClass.isClassDef && !isPrimitive(valueClass) && valueClass.typeRef <:< TypeRepr.of[AnyVal]) {
          val cls = classOf(term, valueClass)
          callMethod(term, symbol, cls, cls.getConstructors.head.newInstance(x).asInstanceOf[AnyRef], args.map(_.get))
        } else callMethod(term, symbol, x.getClass, x, args.map(_.get))
      }

    // Methods of primitives and strings that aren't compiled to calls of methods
    private def evalOperator(name: String, x: AnyRef, args: List[Binding]): Option[AnyRef] = args match
      case Nil => name match
        case "unary_!" => new Some(BoxesRunTime.takeNot(x))
        case "unary_-" => new Some(BoxesRunTime.negate(x))
        case "toInt" => new Some(BoxesRunTime.toInteger(x))
        case "toLong" => new Some(BoxesRunTime.toLong(x))
        case "toChar" => new Some(BoxesRunTime.toCharacter(x))
        case "asInstanceOf" => new Some(x)
        case _ => None
      case arg :: Nil => name match
        case "&&" => new Some(if (x == java.lang.Boolean.TRUE) arg.get else x)
        case "||" => new Some(if (x == java.lang.Boolean.TRUE) x else arg.get)
        case "==" => new Some(BoxesRunTime.boxToBoolean(BoxesRunTime.equals(x, arg.get)))
        case "!=" => new Some(BoxesRunTime.boxToBoolean(!BoxesRunTime.equals(x, arg.get)))
        case "+" =>
          val y = arg.get
          new Some(if (x.isInstanceOf[String] || y.isInstanceOf[String]) s"$x$y" else BoxesRunTime.add(x, y))
        case "-" => new Some(BoxesRunTime.subtract(x, arg.get))
        case "*" => new Some(BoxesRunTime.multiply(x, arg.get))
        case "/" => new Some(BoxesRunTime.divide(x, arg.get))
        case "%" => new Some(BoxesRunTime.takeModulo(x, arg.get))
        case "<" => new Some(BoxesRunTime.testLessThan(x, arg.get))
        case "<=" => new Some(BoxesRunTime.testLessOrEqualThan(x, arg.get))
        case ">" => new Some(BoxesRunTime.testGreaterThan(x, arg.get))
        case ">=" => new Some(BoxesRunTime.testGreaterOrEqualThan(x, arg.get))
        case _ => None
      case _ => None

    private def callMethod(term: Term, symbol: Symbol, cls: Class[?], x: AnyRef, args: List[AnyRef]): AnyRef = {
      val name = NameTransformer.encode(symbol.name)
      val signature = symbol.signature
      val paramNames = signature.paramSigs.collect { case name: String => name }
      val methods = cls.getMethods.filter(m => m.getName == name && isApplicable(m.getParameterTypes, args))
      // Overloaded methods are selected by erased types of their parameters and results
      methods.sortBy { m =>
        if (!m.getParameterTypes.map(typeName).sameElements(paramNames)) 2
        else if (typeName(m.getReturnType) != signature.resultSig) 1
        else 0
      }.headOption match
        case Some(method) =>
          method.trySetAccessible() // for public methods of non-public classes
          try method.invoke(x, method.getParameterTypes.toSeq.zip(args).map(toArgument)*) catch {
            case ex: InvocationTargetException => ex.getCause match
              case cause: CompileTimeEvalException => throw cause
              case cause => fail(s"Call of '${symbol.fullName}' failed: $cause", term, cause)
            case NonFatal(ex) => fail(s"Can't call '${symbol.fullName}': $ex", term, ex)
          }
        case _ =>
          if (args.nonEmpty) unsupported(term)
          else {
            try cls.getField(name).get(x) catch {
              case NonFatal(_) => unsupported(term)
            }
          }
    }

    private def isApplicable(paramTypes: Array[Class[?]], args: List[AnyRef]): Boolean =
      paramTypes.length == args.size && paramTypes.toSeq.zip(args).forall { (paramType, arg) =>
        if (arg eq null) !paramType.isPrimitive
        else if (paramType.isPrimitive) typeName(paramType) == s"scala.${primitiveName(arg)}"
        else paramType.isInstance(arg) || paramType.isArray && arg.isInstanceOf[Seq[?]]
      }

    private def toArgument(paramType: Class[?], arg: AnyRef): AnyRef = arg match
      case xs: Seq[?] if paramType.isArray => // variable arguments of Java methods
        val array = java.lang.reflect.Array.newInstance(paramType.getComponentType, xs.size)
        xs.iterator.zipWithIndex.foreach((x, i) => java.lang.reflect.Array.set(array, i, x))
        array
      case _ => arg

    private def primitiveName(x: AnyRef): String = x match
      case _: java.lang.Integer => "Int"
      case _: java.lang.Character => "Char"
      case _ => x.getClass.getSimpleName

    // Returns a name of the erased type like in signatures of the compiler
    private def typeName(cls: Class[?]): String =
      if (cls.isArray) s"${typeName(cls.getComponentType)}[]"
      else if (cls.isPrimitive) s"scala.${cls.getName.capitalize}"
      else cls.getName

    private def isPrimitive(symbol: Symbol): Boolean = primitiveSymbols(symbol)

    private def isModule(symbol: Symbol): Boolean = !symbol.isNoSymbol && symbol.flags.is(Flags.Module) && !symbol.isPackageDef

    private def module(term: Term, moduleClass: Symbol): AnyRef =
      try classOf(term, moduleClass).getField("MODULE$").get(null) catch {
        case ex@(_: NoSuchFieldException | _: LinkageError) => fail(s"Can't access '${moduleClass.fullName}': $ex", term, ex)
      }

    private def classOf(term: Term, symbol: Symbol): Class[?] =
      val className =
        if (symbol.flags.is(Flags.JavaDefined)) jvmClassName(symbol).stripSuffix("$")
        else jvmClassName(symbol)
      try java.lang.Class.forName(className) catch {
        case ex@(_: ClassNotFoundException | _: LinkageError) =>
          fail(s"Can't access '${symbol.fullName.stripSuffix("$")}'. It should not depend on code from the same compilation module " +
            "where the 'make' macro is called. Use a separated submodule of the project to compile all such dependencies before " +
            "their usage for generation of codecs.", term, ex)
      }

    private def jvmClassName(symbol: Symbol): String =
      val owner = symbol.owner
      val name = NameTransformer.encode(symbol.name)
      if (owner.isPackageDef) {
        if (owner == defn.RootPackage || owner.fullName == "<empty>") name
        else s"${owner.fullName}.$name"
      } else s"${jvmClassName(owner).stripSuffix("$")}$$$name"

    private def constant(x: AnyRef): Option[Constant] = x match
      case null => new Some(NullConstant())
      case x: String => new Some(StringConstant(x))
      case x: java.lang.Boolean => new Some(BooleanConstant(x))
      case x: java.lang.Character => new Some(CharConstant(x))
      case x: java.lang.Byte => new Some(ByteConstant(x))
      case x: java.lang.Short => new Some(ShortConstant(x))
      case x: java.lang.Integer => new Some(IntConstant(x))
      case x: java.lang.Long => new Some(LongConstant(x))
      case x: java.lang.Float => new Some(FloatConstant(x))
      case x: java.lang.Double => new Some(DoubleConstant(x))
      case _ => None

    private lazy val stringContextSymbol = Symbol.requiredClass("scala.StringContext")
    private lazy val primitiveSymbols = Set(defn.BooleanClass, defn.ByteClass, defn.ShortClass, defn.IntClass,
      defn.LongClass, defn.FloatClass, defn.DoubleClass, defn.CharClass, defn.UnitClass)
  }
}
