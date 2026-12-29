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

import scala.quoted._

private[opt] object OptMacros {
  // `IArray` and named tuples are opaque types without the `AnyRef` upper bound, so they cannot be matched as other reference types.
  // Named tuples are found by name because this module is compiled by the Scala version that doesn't have them
  def isOpaqueReference[A: Type](using Quotes): Expr[Boolean] = {
    import quotes.reflect._

    val tpe = TypeRepr.of[A]
    Expr(!(tpe =:= TypeRepr.of[Nothing]) && (tpe <:< TypeRepr.of[IArray[Any]] || {
      val moduleSym = defn.ScalaPackageClass.declaredField("NamedTuple")
      moduleSym != Symbol.noSymbol && {
        val sym = moduleSym.typeMember("AnyNamedTuple")
        sym != Symbol.noSymbol && tpe <:< moduleSym.termRef.select(sym)
      }
    }))
  }

  // Cases of a function literal are moved to the pattern matching to avoid creation of the function. References to its
  // parameter, including the selector, are replaced by the value, that should be a pure expression
  def collect[A: Type, B: Type](x: Expr[A], pf: Expr[PartialFunction[A, B]])(using Quotes): Expr[Opt[B]] = {
    import quotes.reflect._

    def literal(term: Term): Option[(Symbol, Term, List[CaseDef])] = term match
      case Inlined(_, Nil, t) => literal(t)
      case Typed(t, _) => literal(t)
      case Block(Nil, t) => literal(t)
      case Block(List(DefDef(_, List(TermParamClause(List(param))), _, Some(Match(selector, cases)))), Closure(_, _)) =>
        Some((param.symbol, selector, cases))
      case _ => None

    literal(pf.asTerm) match
      case Some((param, selector, cases)) =>
        val value = x.asTerm
        val substitution = new TreeMap {
          override def transformTerm(tree: Term)(owner: Symbol): Term = tree match
            case ident: Ident if ident.symbol == param => value
            case _ => super.transformTerm(tree)(owner)
        }
        val owner = Symbol.spliceOwner
        Match(substitution.transformTerm(selector)(owner), cases.map { case CaseDef(pattern, guard, rhs) =>
          CaseDef(pattern, guard.map(substitution.transformTerm(_)(owner)),
            '{ Opt[B](${ substitution.transformTerm(rhs)(owner).asExprOf[B] }) }.asTerm)
        } :+ CaseDef(Wildcard(), None, '{ Opt.empty[B] }.asTerm)).changeOwner(owner).asExprOf[Opt[B]]
      case _ => '{ // the function is called once, as `Option.collect` does
        val result = $pf.applyOrElse[A, Any]($x, OptImpl.noMatch)
        if (result.asInstanceOf[AnyRef] eq OptImpl.noMatch) Opt.empty[B]
        else Opt[B](result.asInstanceOf[B])
      }
  }
}
