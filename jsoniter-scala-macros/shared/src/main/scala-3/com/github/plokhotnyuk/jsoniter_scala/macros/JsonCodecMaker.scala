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

import java.lang.Character._
import java.time._
import java.math.MathContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import com.github.plokhotnyuk.jsoniter_scala.opt._
import com.github.plokhotnyuk.jsoniter_scala.macros.CompileTimeEval._
import scala.annotation._
import scala.annotation.meta.field
import scala.collection.{BitSet, immutable, mutable}
import scala.collection.mutable.Growable
import scala.collection.mutable.ArrayBuffer
import scala.language.implicitConversions
import scala.quoted._
import scala.reflect.ClassTag

/**
  * Sets the JSON name of a field, an ADT leaf class or object, or an enum value. Has priority over name mappers of
  * [[CodecMakerConfig]].
  *
  * @param name the name in JSON
  */
@field
final class named(val name: String) extends StaticAnnotation

/**
  * Skips the field in both parsing and serialization. The field must have a default value.
  *
  * Don't confuse it with `scala.transient`, that is ignored unless `CodecMakerConfig.withScalaTransientSupport(true)`
  * is used.
  */
@field
final class transient extends StaticAnnotation

/** Reads and writes numbers and booleans of the field as JSON strings, including ones in collections and options. */
@field
final class stringified extends StaticAnnotation

/**
  * Configuration of codec derivation by `JsonCodecMaker.make` calls.
  *
  * BEWARE: A `make` call fails to compile if its configuration depends on code from the same compilation module.
  * Compile such dependencies in a separate submodule.
  *
  * These mappers have no such dependencies and can be composed: `JsonCodecMaker.enforceCamelCase`,
  * `JsonCodecMaker.enforce_snake_case`, `JsonCodecMaker.enforce-kebab-case`, and `JsonCodecMaker.simpleClassName`, e.g.
  * `s => JsonCodecMaker.enforce_snake_case(JsonCodecMaker.simpleClassName(s))`.
  *
  * Limits of parsed values protect from untrusted input, so increase them with care.
  *
  * Each option has a `with...` method that returns a changed copy. Details of options are below.
  *
  * @param fieldNameMapper        maps names of case class fields to JSON keys (an identity function by default)
  * @param javaEnumValueNameMapper maps names of Java enum values to JSON strings (an identity function by default)
  * @param adtLeafClassNameMapper maps full names of ADT leaf classes and objects to discriminator values
  *                               (`JsonCodecMaker.simpleClassName` by default)
  * @param discriminatorFieldName the name of the discriminator field, or `None` for the alternative representation of
  *                               ADTs: strings for objects and wrapper JSON objects for classes (`Some("type")` by
  *                               default)
  * @param isStringified          turns on stringification of numbers and booleans in collections, options and value
  *                               classes (`false` by default)
  * @param mapAsArray             turns on serialization and parsing of maps as JSON arrays of key-value pairs, which
  *                               allows `JsonValueCodec` instances for keys (`false` by default)
  * @param skipUnexpectedFields   turns on skipping of unexpected fields, otherwise they cause a parse exception (`true`
  *                               by default)
  * @param transientDefault       turns on skipping serialization of fields with default values of the primary
  *                               constructor (`true` by default)
  * @param transientEmpty         turns on skipping serialization of fields with empty arrays or collections (`true` by
  *                               default)
  * @param transientNone          turns on skipping serialization of fields with `None` or `Opt.empty` values (`true` by default)
  * @param requireCollectionFields turns on checking of presence of collection fields when parsing, and serialization of
  *                                empty ones (`false` by default)
  * @param bigDecimalPrecision    the precision of parsed `BigDecimal` values (34 by default, as for decimal128)
  * @param bigDecimalScaleLimit   the exclusive limit of the absolute scale of parsed `BigDecimal` values (6178 by
  *                               default, as for decimal128)
  * @param bigDecimalDigitsLimit  the exclusive limit of mantissa digits in parsed `BigDecimal` values before rounding
  *                               (308 by default)
  * @param bigIntDigitsLimit      the exclusive limit of decimal digits in parsed `BigInt` values (308 by default)
  * @param bitSetValueLimit       the exclusive limit of values in parsed bit sets (1024 by default)
  * @param mapMaxInsertNumber     the max number of inserts into parsed maps (1024 by default, see
  *                               https://github.com/scala/bug/issues/11203 )
  * @param setMaxInsertNumber     the max number of inserts into parsed sets, except bit sets (1024 by default, see
  *                               https://github.com/scala/bug/issues/11203 )
  * @param allowRecursiveTypes    turns on support of recursive types (`false` by default, because untrusted input can
  *                               cause stack overflow errors)
  * @param requireDiscriminatorFirst requires the discriminator field to be the first field of JSON objects (`true` by
  *                                  default, because a discriminator at the end of nested objects causes CPU overuse)
  * @param useScalaEnumValueId    turns on parsing and serialization of Scala enumeration values by their ids (`false`
  *                               by default)
  * @param skipNestedOptionValues turns on skipping of some values of options nested more than 2 times, and
  *                               distinguishing of `null` and missing fields with `Option[Option[?]]` values (`false`
  *                               by default)
  * @param circeLikeObjectEncoding turns on serialization and parsing of Scala objects as JSON objects with a key and an
  *                                empty object value, like `{"EnumValue":{}}` (`false` by default)
  * @param decodingOnly           turns on generation of the decoding implementation only (`false` by default)
  * @param encodingOnly           turns on generation of the encoding implementation only (`false` by default)
  * @param requireDefaultFields   turns on checking of presence of fields with default values when parsing, and their
  *                               serialization (`false` by default)
  * @param checkFieldDuplication  turns on checking of duplicated fields when parsing classes, otherwise the last
  *                               value of a duplicated field wins, but the first value of a duplicated discriminator
  *                               field is used, and implicit codecs of non-reference types get previous values as
  *                               defaults (`true` by default)
  * @param scalaTransientSupport  turns on support of `scala.transient` (`false` by default)
  * @param inlineOneValueClasses  turns on inlined codecs for non-value classes whose primary constructor has one
  *                               argument (`false` by default)
  * @param alwaysEmitDiscriminator turns on serialization of the discriminator field by codecs of ADT leaf classes, not
  *                                only of ADT base classes, while decoders still don't require it (`false` by default)
  * @param transientNull          turns on skipping serialization of fields with `null` values (`false` by default)
  * @param useDefaultForNullOrEmpty turns on parsing of JSON `null` values of option fields, and of JSON `null` values or
  *                                empty JSON arrays and objects of collection fields, as default values of those fields,
  *                                otherwise default values are used for missing fields only (`true` by default)
  * @param allowNullForCollections turns on parsing of JSON `null` values as empty collections, arrays, and maps, or as
  *                                default values of collection fields when `useDefaultForNullOrEmpty` is turned on,
  *                                otherwise they cause a parse exception (`true` by default)
  * @param allowStringifiedNumbers turns on parsing of numbers from both JSON numbers and JSON strings, while
  *                                serialization of numbers stays the same (`false` by default)
  * @param allowDecimalNotationForIntegers turns on parsing of `Byte`, `Short`, `Int`, `Long`, and `BigInt` values from
  *                                JSON numbers with fractions or exponents, like `1.0` or `1e0`, when they are whole
  *                                numbers in the range of the type (`false` by default)
  * @param distinguishNullAndMissingNestedOptions turns on parsing of JSON `null` values as `Some(None)`, and of
  *                                missing fields as `None`, for `Option[Option[?]]` values when `skipNestedOptionValues`
  *                                is turned on, otherwise both are parsed as `None` (`true` by default)
  * @param deriveNestedClasses    turns on derivation of codecs for nested classes, objects, ADTs, and enums, otherwise
  *                               they require implicit codecs like with circe's semi-automatic derivation, and map keys
  *                               of value classes (including inlined one-value classes) and enums require custom key
  *                               codecs, or value codecs when `mapAsArray` is turned on; options, tuples, named tuples,
  *                               opaque types (but not their underlying types), recursive references to the derived
  *                               type, and cases of derived ADTs are still derived, ignoring implicit codecs of leaf
  *                               classes when the discriminator field is used; recursion across implicit codecs is not
  *                               checked by `allowRecursiveTypes` (`true` by default)
  */
class CodecMakerConfig private[macros] (
    val fieldNameMapper: NameMapper,
    val javaEnumValueNameMapper: NameMapper,
    val adtLeafClassNameMapper: NameMapper,
    val discriminatorFieldName: Option[String],
    val isStringified: Boolean,
    val mapAsArray: Boolean,
    val skipUnexpectedFields: Boolean,
    val transientDefault: Boolean,
    val transientEmpty: Boolean,
    val transientNone: Boolean,
    val requireCollectionFields: Boolean,
    val bigDecimalPrecision: Int,
    val bigDecimalScaleLimit: Int,
    val bigDecimalDigitsLimit: Int,
    val bigIntDigitsLimit: Int,
    val bitSetValueLimit: Int,
    val mapMaxInsertNumber: Int,
    val setMaxInsertNumber: Int,
    val allowRecursiveTypes: Boolean,
    val requireDiscriminatorFirst: Boolean,
    val useScalaEnumValueId: Boolean,
    val skipNestedOptionValues: Boolean,
    val circeLikeObjectEncoding: Boolean,
    val decodingOnly: Boolean,
    val encodingOnly: Boolean,
    val requireDefaultFields: Boolean,
    val checkFieldDuplication: Boolean,
    val scalaTransientSupport: Boolean,
    val inlineOneValueClasses: Boolean,
    val alwaysEmitDiscriminator: Boolean,
    val transientNull: Boolean,
    val useDefaultForNullOrEmpty: Boolean,
    val allowNullForCollections: Boolean,
    val allowStringifiedNumbers: Boolean,
    val allowDecimalNotationForIntegers: Boolean,
    val distinguishNullAndMissingNestedOptions: Boolean,
    val deriveNestedClasses: Boolean) {
  /** Sets the mapper of field names to JSON keys (an identity function by default). */
  def withFieldNameMapper(fieldNameMapper: PartialFunction[String, String]): CodecMakerConfig =
    copy(fieldNameMapper = fieldNameMapper)

  /** Sets the mapper of Java enum value names to JSON strings (an identity function by default). */
  def withJavaEnumValueNameMapper(javaEnumValueNameMapper: PartialFunction[String, String]): CodecMakerConfig =
    copy(javaEnumValueNameMapper = javaEnumValueNameMapper)

  /**
    * Sets the mapper of full names of ADT leaf classes and objects to discriminator values
    * (`JsonCodecMaker.simpleClassName` by default).
    */
  def withAdtLeafClassNameMapper(adtLeafClassNameMapper: String => String): CodecMakerConfig =
    copy(adtLeafClassNameMapper = adtLeafClassNameMapper)

  /** Sets the name of the discriminator field, or `None` for ADTs without it (`Some("type")` by default). */
  def withDiscriminatorFieldName(discriminatorFieldName: Option[String]): CodecMakerConfig =
    copy(discriminatorFieldName = discriminatorFieldName)

  /** Turns on serialization of the discriminator field by codecs of ADT leaf classes (`false` by default). */
  def withAlwaysEmitDiscriminator(alwaysEmitDiscriminator: Boolean): CodecMakerConfig =
    copy(alwaysEmitDiscriminator = alwaysEmitDiscriminator)

  /**
    * Turns on stringification of numbers and booleans in collections, options, and value classes (`false` by default).
    */
  def withIsStringified(isStringified: Boolean): CodecMakerConfig = copy(isStringified = isStringified)

  /** Turns on representation of maps as JSON arrays of key-value pairs (`false` by default). */
  def withMapAsArray(mapAsArray: Boolean): CodecMakerConfig = copy(mapAsArray = mapAsArray)

  /** Turns on skipping of unexpected fields, otherwise they cause a parse exception (`true` by default). */
  def withSkipUnexpectedFields(skipUnexpectedFields: Boolean): CodecMakerConfig =
    copy(skipUnexpectedFields = skipUnexpectedFields)

  /** Turns on skipping serialization of fields with default values (`true` by default). */
  def withTransientDefault(transientDefault: Boolean): CodecMakerConfig = copy(transientDefault = transientDefault)

  /** Turns on skipping serialization of fields with empty arrays or collections (`true` by default). */
  def withTransientEmpty(transientEmpty: Boolean): CodecMakerConfig = copy(transientEmpty = transientEmpty)

  /** Turns on skipping serialization of fields with empty options (`true` by default). */
  def withTransientNone(transientNone: Boolean): CodecMakerConfig = copy(transientNone = transientNone)

  /**
    * Turns on checking of presence of collection fields when parsing (`false` by default). Requires `transientEmpty` to
    * be turned off.
    */
  def withRequireCollectionFields(requireCollectionFields: Boolean): CodecMakerConfig =
    copy(requireCollectionFields = requireCollectionFields)

  /** Sets the precision of parsed `BigDecimal` values (34 by default). */
  def withBigDecimalPrecision(bigDecimalPrecision: Int): CodecMakerConfig =
    copy(bigDecimalPrecision = bigDecimalPrecision)

  /** Sets the exclusive limit of the absolute scale of parsed `BigDecimal` values (6178 by default). */
  def withBigDecimalScaleLimit(bigDecimalScaleLimit: Int): CodecMakerConfig =
    copy(bigDecimalScaleLimit = bigDecimalScaleLimit)

  /** Sets the exclusive limit of mantissa digits in parsed `BigDecimal` values before rounding (308 by default). */
  def withBigDecimalDigitsLimit(bigDecimalDigitsLimit: Int): CodecMakerConfig =
    copy(bigDecimalDigitsLimit = bigDecimalDigitsLimit)

  /** Sets the exclusive limit of decimal digits in parsed `BigInt` values (308 by default). */
  def withBigIntDigitsLimit(bigIntDigitsLimit: Int): CodecMakerConfig = copy(bigIntDigitsLimit = bigIntDigitsLimit)

  /** Sets the exclusive limit of values in parsed bit sets (1024 by default). */
  def withBitSetValueLimit(bitSetValueLimit: Int): CodecMakerConfig = copy(bitSetValueLimit = bitSetValueLimit)

  /** Sets the max number of inserts into parsed maps (1024 by default). */
  def withMapMaxInsertNumber(mapMaxInsertNumber: Int): CodecMakerConfig = copy(mapMaxInsertNumber = mapMaxInsertNumber)

  /** Sets the max number of inserts into parsed sets, except bit sets (1024 by default). */
  def withSetMaxInsertNumber(setMaxInsertNumber: Int): CodecMakerConfig = copy(setMaxInsertNumber = setMaxInsertNumber)

  /**
    * Turns on support of recursive types (`false` by default). Untrusted input can cause stack overflow errors for
    * them.
    */
  def withAllowRecursiveTypes(allowRecursiveTypes: Boolean): CodecMakerConfig =
    copy(allowRecursiveTypes = allowRecursiveTypes)

  /** Requires the discriminator field to be the first field of JSON objects (`true` by default). */
  def withRequireDiscriminatorFirst(requireDiscriminatorFirst: Boolean): CodecMakerConfig =
    copy(requireDiscriminatorFirst = requireDiscriminatorFirst)

  /** Turns on representation of Scala enumeration values by their ids (`false` by default). */
  def withUseScalaEnumValueId(useScalaEnumValueId: Boolean): CodecMakerConfig =
    copy(useScalaEnumValueId = useScalaEnumValueId)

  /** Turns on distinguishing of `null` and missing fields with nested options (`false` by default). */
  def withSkipNestedOptionValues(skipNestedOptionValues: Boolean): CodecMakerConfig =
    copy(skipNestedOptionValues = skipNestedOptionValues)

  /**
    * Turns on representation of Scala objects like `{"EnumValue":{}}` (`false` by default). Requires
    * `discriminatorFieldName` to be `None`.
    */
  def withCirceLikeObjectEncoding(circeLikeObjectEncoding: Boolean): CodecMakerConfig =
    copy(circeLikeObjectEncoding = circeLikeObjectEncoding)

  /** Turns on generation of the decoding implementation only (`false` by default). */
  def withDecodingOnly(decodingOnly: Boolean): CodecMakerConfig =
    copy(decodingOnly = decodingOnly)

  /** Turns on generation of the encoding implementation only (`false` by default). */
  def withEncodingOnly(encodingOnly: Boolean): CodecMakerConfig =
    copy(encodingOnly = encodingOnly)

  /**
    * Turns on checking of presence of fields with default values when parsing (`false` by default). Requires
    * `transientDefault` to be turned off.
    */
  def withRequireDefaultFields(requireDefaultFields: Boolean): CodecMakerConfig =
    copy(requireDefaultFields = requireDefaultFields)

  /** Turns on checking of duplicated fields when parsing classes (`true` by default). */
  def withCheckFieldDuplication(checkFieldDuplication: Boolean): CodecMakerConfig =
    copy(checkFieldDuplication = checkFieldDuplication)

  /** Turns on support of `scala.transient` (`false` by default). */
  def withScalaTransientSupport(scalaTransientSupport: Boolean): CodecMakerConfig =
    copy(scalaTransientSupport = scalaTransientSupport)

  /** Turns on inlined codecs for non-value classes with one constructor argument (`false` by default). */
  def withInlineOneValueClasses(inlineOneValueClasses: Boolean): CodecMakerConfig =
    copy(inlineOneValueClasses = inlineOneValueClasses)

  /** Turns on skipping serialization of fields with `null` values (`false` by default). */
  def withTransientNull(transientNull: Boolean): CodecMakerConfig = copy(transientNull = transientNull)

  /**
    * Turns on parsing of `null` options, and `null` or empty collections, as default values of their fields (`true` by
    * default).
    */
  def withUseDefaultForNullOrEmpty(useDefaultForNullOrEmpty: Boolean): CodecMakerConfig =
    copy(useDefaultForNullOrEmpty = useDefaultForNullOrEmpty)

  /** Turns on parsing of JSON `null` values as empty collections, arrays, and maps (`true` by default). */
  def withAllowNullForCollections(allowNullForCollections: Boolean): CodecMakerConfig =
    copy(allowNullForCollections = allowNullForCollections)

  /** Turns on parsing of numbers from both JSON numbers and JSON strings (`false` by default). */
  def withAllowStringifiedNumbers(allowStringifiedNumbers: Boolean): CodecMakerConfig =
    copy(allowStringifiedNumbers = allowStringifiedNumbers)

  /** Turns on parsing of integers from whole JSON numbers like `1.0` or `1e0` (`false` by default). */
  def withAllowDecimalNotationForIntegers(allowDecimalNotationForIntegers: Boolean): CodecMakerConfig =
    copy(allowDecimalNotationForIntegers = allowDecimalNotationForIntegers)

  /**
    * Turns on parsing of JSON `null` as `Some(None)` for nested options when `skipNestedOptionValues` is turned on
    * (`true` by default).
    */
  def withDistinguishNullAndMissingNestedOptions(distinguishNullAndMissingNestedOptions: Boolean): CodecMakerConfig =
    copy(distinguishNullAndMissingNestedOptions = distinguishNullAndMissingNestedOptions)

  /** Turns on derivation of codecs for nested classes, otherwise they require implicit codecs (`true` by default). */
  def withDeriveNestedClasses(deriveNestedClasses: Boolean): CodecMakerConfig =
    copy(deriveNestedClasses = deriveNestedClasses)

  private def copy(fieldNameMapper: NameMapper = fieldNameMapper,
                   javaEnumValueNameMapper: NameMapper = javaEnumValueNameMapper,
                   adtLeafClassNameMapper: NameMapper = adtLeafClassNameMapper,
                   discriminatorFieldName: Option[String] = discriminatorFieldName,
                   isStringified: Boolean = isStringified,
                   mapAsArray: Boolean = mapAsArray,
                   skipUnexpectedFields: Boolean = skipUnexpectedFields,
                   transientDefault: Boolean = transientDefault,
                   transientEmpty: Boolean = transientEmpty,
                   transientNone: Boolean = transientNone,
                   requireCollectionFields: Boolean = requireCollectionFields,
                   bigDecimalPrecision: Int = bigDecimalPrecision,
                   bigDecimalScaleLimit: Int = bigDecimalScaleLimit,
                   bigDecimalDigitsLimit: Int = bigDecimalDigitsLimit,
                   bigIntDigitsLimit: Int = bigIntDigitsLimit,
                   bitSetValueLimit: Int = bitSetValueLimit,
                   mapMaxInsertNumber: Int = mapMaxInsertNumber,
                   setMaxInsertNumber: Int = setMaxInsertNumber,
                   allowRecursiveTypes: Boolean = allowRecursiveTypes,
                   requireDiscriminatorFirst: Boolean = requireDiscriminatorFirst,
                   useScalaEnumValueId: Boolean = useScalaEnumValueId,
                   skipNestedOptionValues: Boolean = skipNestedOptionValues,
                   circeLikeObjectEncoding: Boolean = circeLikeObjectEncoding,
                   decodingOnly: Boolean = decodingOnly,
                   encodingOnly: Boolean = encodingOnly,
                   requireDefaultFields: Boolean = requireDefaultFields,
                   checkFieldDuplication: Boolean = checkFieldDuplication,
                   scalaTransientSupport: Boolean = scalaTransientSupport,
                   inlineOneValueClasses: Boolean = inlineOneValueClasses,
                   alwaysEmitDiscriminator: Boolean = alwaysEmitDiscriminator,
                   transientNull: Boolean = transientNull,
                   useDefaultForNullOrEmpty: Boolean = useDefaultForNullOrEmpty,
                   allowNullForCollections: Boolean = allowNullForCollections,
                   allowStringifiedNumbers: Boolean = allowStringifiedNumbers,
                   allowDecimalNotationForIntegers: Boolean = allowDecimalNotationForIntegers,
                   distinguishNullAndMissingNestedOptions: Boolean = distinguishNullAndMissingNestedOptions,
                   deriveNestedClasses: Boolean = deriveNestedClasses): CodecMakerConfig =
    new CodecMakerConfig(
      fieldNameMapper = fieldNameMapper,
      javaEnumValueNameMapper = javaEnumValueNameMapper,
      adtLeafClassNameMapper = adtLeafClassNameMapper,
      discriminatorFieldName = discriminatorFieldName,
      isStringified = isStringified,
      mapAsArray= mapAsArray,
      skipUnexpectedFields = skipUnexpectedFields,
      transientDefault = transientDefault,
      transientEmpty = transientEmpty,
      transientNone = transientNone,
      requireCollectionFields = requireCollectionFields,
      bigDecimalPrecision = bigDecimalPrecision,
      bigDecimalScaleLimit = bigDecimalScaleLimit,
      bigDecimalDigitsLimit = bigDecimalDigitsLimit,
      bigIntDigitsLimit = bigIntDigitsLimit,
      bitSetValueLimit = bitSetValueLimit,
      mapMaxInsertNumber = mapMaxInsertNumber,
      setMaxInsertNumber = setMaxInsertNumber,
      allowRecursiveTypes = allowRecursiveTypes,
      requireDiscriminatorFirst = requireDiscriminatorFirst,
      useScalaEnumValueId = useScalaEnumValueId,
      skipNestedOptionValues = skipNestedOptionValues,
      circeLikeObjectEncoding = circeLikeObjectEncoding,
      decodingOnly = decodingOnly,
      encodingOnly = encodingOnly,
      requireDefaultFields = requireDefaultFields,
      checkFieldDuplication = checkFieldDuplication,
      scalaTransientSupport = scalaTransientSupport,
      inlineOneValueClasses = inlineOneValueClasses,
      alwaysEmitDiscriminator = alwaysEmitDiscriminator,
      transientNull = transientNull,
      useDefaultForNullOrEmpty = useDefaultForNullOrEmpty,
      allowNullForCollections = allowNullForCollections,
      allowStringifiedNumbers = allowStringifiedNumbers,
      allowDecimalNotationForIntegers = allowDecimalNotationForIntegers,
      distinguishNullAndMissingNestedOptions = distinguishNullAndMissingNestedOptions,
      deriveNestedClasses = deriveNestedClasses)
}

/** The default configuration of codec derivation. Use its `with...` methods to create other ones. */
object CodecMakerConfig extends CodecMakerConfig(
  fieldNameMapper = JsonCodecMaker.partialIdentity,
  javaEnumValueNameMapper = JsonCodecMaker.partialIdentity,
  adtLeafClassNameMapper = JsonCodecMaker.simpleClassName,
  discriminatorFieldName = new Some("type"),
  isStringified = false,
  mapAsArray = false,
  skipUnexpectedFields = true,
  transientDefault = true,
  transientEmpty = true,
  transientNone = true,
  requireCollectionFields = false,
  bigDecimalPrecision = 34,
  bigDecimalScaleLimit = 6178,
  bigDecimalDigitsLimit = 308,
  bigIntDigitsLimit = 308,
  bitSetValueLimit = 1024,
  mapMaxInsertNumber = 1024,
  setMaxInsertNumber = 1024,
  allowRecursiveTypes = false,
  requireDiscriminatorFirst = true,
  useScalaEnumValueId = false,
  skipNestedOptionValues = false,
  circeLikeObjectEncoding = false,
  encodingOnly = false,
  decodingOnly = false,
  requireDefaultFields = false,
  checkFieldDuplication = true,
  scalaTransientSupport = false,
  inlineOneValueClasses = false,
  alwaysEmitDiscriminator = false,
  transientNull = false,
  useDefaultForNullOrEmpty = true,
  allowNullForCollections = true,
  allowStringifiedNumbers = false,
  allowDecimalNotationForIntegers = false,
  distinguishNullAndMissingNestedOptions = true,
  deriveNestedClasses = true) {

  /**
    * Turns on printing of generated codecs during compilation:
    * {{{
    * given CodecMakerConfig.PrintCodec with {}
    * val codec = JsonCodecMaker.make[MyClass]
    * }}}
    **/
  class PrintCodec

  private[macros] given FromExpr[CodecMakerConfig] with {
    def unapply(x: Expr[CodecMakerConfig])(using Quotes): Option[CodecMakerConfig] = {
      import quotes.reflect._

      x match
        case '{ CodecMakerConfig } => new Some(CodecMakerConfig)
        case '{ ($x: CodecMakerConfig).withDiscriminatorFieldName($v) } => new Some(x.valueOrAbort.withDiscriminatorFieldName(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withFieldNameMapper($v) } => new Some(x.valueOrAbort.copy(fieldNameMapper = ExprPartialFunctionWrapper(v)))
        case '{ ($x: CodecMakerConfig).withJavaEnumValueNameMapper($v) } => new Some(x.valueOrAbort.copy(javaEnumValueNameMapper = ExprPartialFunctionWrapper(v)))
        case '{ ($x: CodecMakerConfig).withAdtLeafClassNameMapper($v) } => new Some(x.valueOrAbort.copy(adtLeafClassNameMapper = ExprPartialFunctionWrapper('{ { case x => $v(x) } })))
        case '{ ($x: CodecMakerConfig).withAllowRecursiveTypes($v) } => new Some(x.valueOrAbort.withAllowRecursiveTypes(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withRequireDiscriminatorFirst($v) } => new Some(x.valueOrAbort.copy(requireDiscriminatorFirst = v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withCheckFieldDuplication($v) } => new Some(x.valueOrAbort.withCheckFieldDuplication(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withInlineOneValueClasses($v) } => new Some(x.valueOrAbort.withInlineOneValueClasses(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withUseScalaEnumValueId($v) } => new Some(x.valueOrAbort.withUseScalaEnumValueId(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withIsStringified($v) } => new Some(x.valueOrAbort.withIsStringified(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withDecodingOnly($v) } => new Some(x.valueOrAbort.withDecodingOnly(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withEncodingOnly($v) } => new Some(x.valueOrAbort.withEncodingOnly(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withSkipUnexpectedFields($v) } => new Some(x.valueOrAbort.withSkipUnexpectedFields(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withTransientDefault($v) } => new Some(x.valueOrAbort.withTransientDefault(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withTransientEmpty($v) } => new Some(x.valueOrAbort.withTransientEmpty(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withTransientNone($v) } => new Some(x.valueOrAbort.withTransientNone(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withRequireCollectionFields($v) } => new Some(x.valueOrAbort.withRequireCollectionFields(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withRequireDefaultFields($v) } => new Some(x.valueOrAbort.withRequireDefaultFields(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withScalaTransientSupport($v) } => new Some(x.valueOrAbort.withScalaTransientSupport(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withAlwaysEmitDiscriminator($v) } => new Some(x.valueOrAbort.withAlwaysEmitDiscriminator(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withMapAsArray($v) } => new Some(x.valueOrAbort.withMapAsArray(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withBigDecimalPrecision($v) } => new Some(x.valueOrAbort.withBigDecimalPrecision(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withBigDecimalScaleLimit($v) } => new Some(x.valueOrAbort.withBigDecimalScaleLimit(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withBigDecimalDigitsLimit($v) } => new Some(x.valueOrAbort.withBigDecimalDigitsLimit(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withBigIntDigitsLimit($v) } => new Some(x.valueOrAbort.copy(bigIntDigitsLimit = v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withBitSetValueLimit($v) } => new Some(x.valueOrAbort.withBitSetValueLimit(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withMapMaxInsertNumber($v) } => new Some(x.valueOrAbort.withMapMaxInsertNumber(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withSetMaxInsertNumber($v) } => new Some(x.valueOrAbort.withSetMaxInsertNumber(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withSkipNestedOptionValues($v) } => new Some(x.valueOrAbort.withSkipNestedOptionValues(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withCirceLikeObjectEncoding($v) } => new Some(x.valueOrAbort.withCirceLikeObjectEncoding(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withTransientNull($v) } => new Some(x.valueOrAbort.withTransientNull(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withUseDefaultForNullOrEmpty($v) } => new Some(x.valueOrAbort.withUseDefaultForNullOrEmpty(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withAllowNullForCollections($v) } => new Some(x.valueOrAbort.withAllowNullForCollections(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withAllowStringifiedNumbers($v) } => new Some(x.valueOrAbort.withAllowStringifiedNumbers(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withAllowDecimalNotationForIntegers($v) } => new Some(x.valueOrAbort.withAllowDecimalNotationForIntegers(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withDistinguishNullAndMissingNestedOptions($v) } => new Some(x.valueOrAbort.withDistinguishNullAndMissingNestedOptions(v.valueOrAbort))
        case '{ ($x: CodecMakerConfig).withDeriveNestedClasses($v) } => new Some(x.valueOrAbort.withDeriveNestedClasses(v.valueOrAbort))
        case other =>
          report.error(s"Can't interpret ${other.show} as a constant expression, tree=$other")
          None
    }
  }
}

/**
  * Macros that derive codecs in compile time, and mappers of names for [[CodecMakerConfig]]:
  * {{{
  * case class Device(id: Int, model: String)
  *
  * case class User(name: String, devices: Seq[Device])
  *
  * given codec: JsonValueCodec[User] = JsonCodecMaker.make
  * }}}
  * Only the type that is passed to parsing and serialization routines needs a codec, nested types are derived with it.
  */
object JsonCodecMaker {
  /**
    * Keeps names as is. It is the default mapper of field names and Java enum values.
    *
    * @return the given string
    */
  val partialIdentity: PartialFunction[String, String] = { case s => s }

  /**
    * Maps names to camelCase: `item_name` to `itemName`, and `URLPath` to `urlPath`.
    *
    * @return the transformed name
    */
  val enforceCamelCase: PartialFunction[String, String] = { case s => enforceCamelOrPascalCase(s, toPascal = false) }

  /**
    * Maps names to PascalCase: `itemName` to `ItemName`, and `URLPath` to `UrlPath`.
    *
    * @return the transformed name
    */
  val EnforcePascalCase: PartialFunction[String, String] = { case s => enforceCamelOrPascalCase(s, toPascal = true) }

  /**
    * Maps names to snake_case, separating digits: `itemName` to `item_name`, and `item2Name` to `item_2_name`.
    *
    * @return the transformed name
    */
  val enforce_snake_case: PartialFunction[String, String] =
    { case s => enforceSnakeOrKebabCaseWithSeparatedNonAlphabetic(s, '_') }

  /**
    * Maps names to snake_case, without separation of digits: `itemName` to `item_name`, and `item2Name` to
    * `item2_name`.
    *
    * @return the transformed name
    */
  val enforce_snake_case2: PartialFunction[String, String] =
    { case s => enforceSnakeOrKebabCaseWithJoinedNonAphabetic(s, '_') }

  /**
    * Maps names to kebab-case, separating digits: `itemName` to `item-name`, and `item2Name` to `item-2-name`.
    *
    * @return the transformed name
    */
  val `enforce-kebab-case`: PartialFunction[String, String] =
    { case s => enforceSnakeOrKebabCaseWithSeparatedNonAlphabetic(s, '-') }

  /**
    * Maps names to kebab-case, without separation of digits: `itemName` to `item-name`, and `item2Name` to
    * `item2-name`.
    *
    * @return the transformed name
    */
  val `enforce-kebab-case2`: PartialFunction[String, String] =
    { case s => enforceSnakeOrKebabCaseWithJoinedNonAphabetic(s, '-') }

  private def enforceCamelOrPascalCase(s: String, toPascal: Boolean): String = {
    val len = s.length
    val sb = new java.lang.StringBuilder(len)
    if (s.indexOf('_') < 0 && s.indexOf('-') < 0) {
      if (len > 0) {
        val firstChar = s.charAt(0)
        sb.append({
          if (toPascal) toUpperCase(firstChar)
          else toLowerCase(firstChar)
        })
        var i = 0
        while (i < len && isUpperCase(s.charAt(i))) i += 1
        if (i > 1 && i < len && isLowerCase(s.charAt(i))) i -= 1
        val limit = Math.max(i, 1)
        i = 1
        while (i < limit) {
          sb.append(toLowerCase(s.charAt(i)))
          i += 1
        }
        while (i < len) {
          sb.append(s.charAt(i))
          i += 1
        }
      }
    } else {
      var i = 0
      var isPrecedingDash = toPascal
      while (i < len) isPrecedingDash = {
        val ch = s.charAt(i)
        i += 1
        (ch == '_' || ch == '-') || {
          val fixedCh =
            if (isPrecedingDash) toUpperCase(ch)
            else toLowerCase(ch)
          sb.append(fixedCh)
          false
        }
      }
    }
    sb.toString
  }

  private def enforceSnakeOrKebabCaseWithSeparatedNonAlphabetic(s: String, separator: Char): String = {
    val len = s.length
    val sb = new java.lang.StringBuilder(len << 1)
    var i = 0
    var isPrecedingLowerCased = false
    while (i < len) isPrecedingLowerCased = {
      val ch = s.charAt(i)
      i += 1
      if (ch == '_' || ch == '-') {
        sb.append(separator)
        false
      } else if (isLowerCase(ch)) {
        sb.append(ch)
        true
      } else {
        if (isPrecedingLowerCased || i > 1 && i < len && isLowerCase(s.charAt(i))) sb.append(separator)
        sb.append(toLowerCase(ch))
        false
      }
    }
    sb.toString
  }

  private def enforceSnakeOrKebabCaseWithJoinedNonAphabetic(s: String, separator: Char): String = {
    val len = s.length
    val sb = new java.lang.StringBuilder(len << 1)
    var i = 0
    var isPrecedingNotUpperCased = false
    while (i < len) isPrecedingNotUpperCased = {
      val ch = s.charAt(i)
      i += 1
      if (ch == '_' || ch == '-') {
        if (i > 1 && i < len && !isAlphabetic(s.charAt(i))) isPrecedingNotUpperCased
        else {
          sb.append(separator)
          false
        }
      } else if (!isUpperCase(ch)) {
        sb.append(ch)
        true
      } else {
        if (isPrecedingNotUpperCased || i > 1 && i < len && isLowerCase(s.charAt(i))) sb.append(separator)
        sb.append(toLowerCase(ch))
        false
      }
    }
    sb.toString
  }

  /**
    * Maps full class names to simple ones, like `com.acme.Payment.Card` to `Card`.
    *
    * @param fullClassName the name to transform
    * @return the transformed name
    */
  def simpleClassName(fullClassName: String): String =
    val lastComponent = fullClassName.substring(Math.max(fullClassName.lastIndexOf('.') + 1, 0))
    var localPrefixIndex = 0
    while (lastComponent.startsWith("_$", localPrefixIndex)) localPrefixIndex += 2
    lastComponent.substring(localPrefixIndex)

  /**
    * Derives a JSON value codec for type `A`.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def make[A]: JsonValueCodec[A] = ${Impl.makeWithDefaultConfig}

  /**
    * Derives a JSON value codec for type `A`, like `make` with the `CodecMakerConfig.withDiscriminatorFieldName(None)`
    * configuration.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def makeWithoutDiscriminator[A]: JsonValueCodec[A] = ${Impl.makeWithoutDiscriminator}

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true)` configuration.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def makeWithRequiredCollectionFields[A]: JsonValueCodec[A] = ${Impl.makeWithRequiredCollectionFields}

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true).withDiscriminatorFieldName(Some("name"))`
    * configuration.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[A]: JsonValueCodec[A] =
    ${Impl.makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName}

  /**
   * Derives a JSON value codec for type `A`, like `make` with the
   * `CodecMakerConfig.withTransientDefault(false).withRequireDefaultFields(true)` configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  inline def makeWithRequiredDefaultFields[A]: JsonValueCodec[A] = ${Impl.makeWithRequiredDefaultFields}

  /**
   * Derives a JSON value codec for type `A`, like `make` with the `CodecMakerConfig.withSkipNestedOptionValues(true)`
   * configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  inline def makeWithSkipNestedOptionValues[A]: JsonValueCodec[A] = ${Impl.makeWithSkipNestedOptionValues}

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withTransientNone(false).withDiscriminatorFieldName(None).withCirceLikeObjectEncoding(true).withRequireCollectionFields(true).withRequireDefaultFields(true).withCheckFieldDuplication(false).withSkipNestedOptionValues(true).withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false).withAllowStringifiedNumbers(true).withAllowDecimalNotationForIntegers(true).withDistinguishNullAndMissingNestedOptions(false)`
    * configuration, which matches decoding and encoding of codecs that are derived by circe with its defaults, except
    * for value classes that are serialized without wrapping JSON objects, ADT values with more than one key in their
    * wrapping JSON objects that are rejected, and JSON `null` values of Scala objects that are accepted. Integer values
    * (`Byte`, `Short`, `Int`, `Long`, and `BigInt`) are parsed slower than by codecs derived by `make`, because they are
    * accepted from JSON numbers with fractions or exponents and from JSON strings, like `1.0`, `1e0`, or `"1"`, so they
    * are parsed as any numbers and boxed.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def makeCirceLike[A]: JsonValueCodec[A] = ${Impl.makeCirceLike}

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withTransientNone(false).withDiscriminatorFieldName(None).withAdtLeafClassNameMapper(x => enforce_snake_case(simpleClassName(x))).withFieldNameMapper(enforce_snake_case).withJavaEnumValueNameMapper(enforce_snake_case).withCirceLikeObjectEncoding(true).withRequireCollectionFields(true).withRequireDefaultFields(true).withCheckFieldDuplication(false).withSkipNestedOptionValues(true).withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false).withAllowStringifiedNumbers(true).withAllowDecimalNotationForIntegers(true).withDistinguishNullAndMissingNestedOptions(false)`
    * configuration, with the same differences from circe and the same slower parsing of integer values as
    * `makeCirceLike`.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def makeCirceLikeSnakeCased[A]: JsonValueCodec[A] = ${Impl.makeCirceLikeSnakeCased}

    /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true)`
   * configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  inline def makeOpenapiLike[A]: JsonValueCodec[A] = ${Impl.makeOpenapiLike}

  /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true).withRequireDiscriminatorFirst(false)`
   * configuration and the given discriminator field name.
   *
   * @tparam A the type to encode and decode
   * @param discriminatorFieldName the name of the discriminator field
   * @return the derived codec
   */
  inline def makeOpenapiLike[A](discriminatorFieldName: String): JsonValueCodec[A] =
    ${Impl.makeOpenapiLike('discriminatorFieldName)}

  /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true).withRequireDiscriminatorFirst(false)`
   * configuration, the given discriminator field name, and the given ADT leaf class name mapper, which receives simple
   * class names.
   *
   * @tparam A the type to encode and decode
   * @param discriminatorFieldName the name of the discriminator field
   * @param adtLeafClassNameMapper maps simple names of ADT leaf classes and objects to discriminator values
   * @return the derived codec
   */
  inline def makeOpenapiLike[A](discriminatorFieldName: String, inline adtLeafClassNameMapper: PartialFunction[String, String]): JsonValueCodec[A] =
    ${Impl.makeOpenapiLike('discriminatorFieldName, 'adtLeafClassNameMapper)}

  /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true).withDiscriminatorFieldName(scala.None)`
   * configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  inline def makeOpenapiLikeWithoutDiscriminator[A]: JsonValueCodec[A] =
    ${Impl.makeOpenapiLikeWithoutDiscriminator}

  /**
    * Derives a JSON value codec for type `A` with the given configuration.
    *
    * @param config the derivation configuration
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  inline def make[A](inline config: CodecMakerConfig): JsonValueCodec[A] = ${Impl.makeWithSpecifiedConfig('config)}

  private[macros] object Impl {
    def makeWithDefaultConfig[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig).make

    def makeWithoutDiscriminator[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withDiscriminatorFieldName(None)).make

    def makeWithRequiredCollectionFields[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true)).make

    def makeWithRequiredDefaultFields[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientDefault(false).withRequireDefaultFields(true)).make

    def makeWithSkipNestedOptionValues[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withSkipNestedOptionValues(true)).make

    def makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true)
        .withDiscriminatorFieldName(Some("name"))).make

    def makeCirceLike[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withTransientNone(false).withDiscriminatorFieldName(None).withCirceLikeObjectEncoding(true)
        .withRequireCollectionFields(true).withRequireDefaultFields(true).withCheckFieldDuplication(false)
        .withSkipNestedOptionValues(true).withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false)
        .withAllowStringifiedNumbers(true).withAllowDecimalNotationForIntegers(true)
        .withDistinguishNullAndMissingNestedOptions(false)).make

    def makeCirceLikeSnakeCased[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig(
        fieldNameMapper = enforce_snake_case,
        javaEnumValueNameMapper = enforce_snake_case,
        adtLeafClassNameMapper = (x: String) => enforce_snake_case(simpleClassName(x)),
        discriminatorFieldName = None,
        isStringified = false,
        mapAsArray = false,
        skipUnexpectedFields = true,
        transientDefault = false,
        transientEmpty = false,
        transientNone = false,
        transientNull = false,
        requireCollectionFields = true,
        bigDecimalPrecision = 34,
        bigDecimalScaleLimit = 6178,
        bigDecimalDigitsLimit = 308,
        bigIntDigitsLimit = 308,
        bitSetValueLimit = 1024,
        mapMaxInsertNumber = 1024,
        setMaxInsertNumber = 1024,
        allowRecursiveTypes = false,
        requireDiscriminatorFirst = true,
        useScalaEnumValueId = false,
        skipNestedOptionValues = true,
        circeLikeObjectEncoding = true,
        decodingOnly = false,
        encodingOnly = false,
        requireDefaultFields = true,
        checkFieldDuplication = false,
        scalaTransientSupport = false,
        inlineOneValueClasses = false,
        alwaysEmitDiscriminator = false,
        useDefaultForNullOrEmpty = false,
        allowNullForCollections = false,
        allowStringifiedNumbers = true,
        allowDecimalNotationForIntegers = true,
        distinguishNullAndMissingNestedOptions = false,
        deriveNestedClasses = true)).make

    def makeOpenapiLike[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true)).make

    def makeOpenapiLike[A: Type](discriminatorFieldName: Expr[String])(using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireDiscriminatorFirst(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true)
        .withDiscriminatorFieldName(Some(discriminatorFieldName.valueOrAbort))).make

    def makeOpenapiLike[A: Type](discriminatorFieldName: Expr[String],
                                 adtLeafClassNameMapper: Expr[PartialFunction[String, String]])(using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true).withRequireDiscriminatorFirst(false)
        .withDiscriminatorFieldName(Some(discriminatorFieldName.valueOrAbort))
        .withAdtLeafClassNameMapper(ExprPartialFunctionWrapper(adtLeafClassNameMapper).apply.unlift
          .compose(PartialFunction.fromFunction(simpleClassName)))).make

    def makeOpenapiLikeWithoutDiscriminator[A: Type](using Quotes): Expr[JsonValueCodec[A]] =
      new JsonCodecMakerInstance(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true)
        .withDiscriminatorFieldName(None)).make

    def makeWithSpecifiedConfig[A: Type](config: Expr[CodecMakerConfig])(using Quotes): Expr[JsonValueCodec[A]] = {
      import quotes.reflect._

      try new JsonCodecMakerInstance(summon[FromExpr[CodecMakerConfig]].unapply(config)
        .fold(report.errorAndAbort(s"Cannot evaluate a parameter of the 'make' macro call for type '${Type.show[A]}'. ")) {
          cfg =>
            if (cfg.requireCollectionFields && cfg.transientEmpty)
              report.errorAndAbort("'requireCollectionFields' and 'transientEmpty' cannot be 'true' simultaneously")
            if (cfg.requireDefaultFields && cfg.transientDefault)
              report.errorAndAbort("'requireDefaultFields' and 'transientDefault' cannot be 'true' simultaneously")
            if (cfg.circeLikeObjectEncoding && cfg.discriminatorFieldName.isDefined)
              report.errorAndAbort("'discriminatorFieldName' should be 'None' when 'circeLikeObjectEncoding' is 'true'")
            if (cfg.alwaysEmitDiscriminator && cfg.discriminatorFieldName.isEmpty)
              report.errorAndAbort("'discriminatorFieldName' should not be 'None' when 'alwaysEmitDiscriminator' is 'true'")
            if (cfg.decodingOnly && cfg.encodingOnly)
              report.errorAndAbort("'decodingOnly' and 'encodingOnly' cannot be 'true' simultaneously")
            cfg
        }).make[A] catch {
        case ex: CompileTimeEvalException => report.errorAndAbort(s"Can't evaluate compile-time expression: ${ex.message}", ex.expr)
      }
    }
  }
}

private class JsonCodecMakerInstance(cfg: CodecMakerConfig)(using Quotes) {
  import quotes.reflect._

  private sealed trait TypeInfo

  private case class JavaEnumValueInfo(value: Symbol, name: String)

  private case class JavaEnumInfo(valueInfos: List[JavaEnumValueInfo], hasTransformed: Boolean, doEncoding: Boolean) extends TypeInfo

  // Values that are defined as public non-lazy `val`s of the Scala enumeration object with their `val` names
  private case class ScalaEnumInfo(stableValues: List[(Term, String)]) extends TypeInfo

  private case class FieldInfo(symbol: Symbol, mappedName: String, getterOrField: Symbol, defaultValue: Option[Term],
                               resolvedTpe: TypeRepr, isTransient: Boolean, isStringified: Boolean, nonTransientFieldIndex: Int)

  private abstract class ParametrizedTypeInfo(val paramLists: List[List[FieldInfo]]) extends TypeInfo {
    val fields: List[FieldInfo] = paramLists.flatten.filter(!_.isTransient)
    // Default values of params from non-first parameter lists depend on values of params from preceding parameter lists
    val withDependentDefaultValues: Set[String] = paramLists.foldLeft(Set.empty[String]) {
      var isFirstParamList = true
      (acc, params) =>
        if (isFirstParamList) {
          isFirstParamList = false
          acc
        } else params.foldLeft(acc) { (acc, fieldInfo) =>
          if (!fieldInfo.isTransient && fieldInfo.defaultValue.isDefined) acc + fieldInfo.mappedName
          else acc
        }
    }

    def genNew(argss: List[List[Term]]): Term
  }

  private case class ClassInfo(tpe: TypeRepr, tpeTypeArgs: List[TypeRepr], primaryConstructor: Symbol,
                               override val paramLists: List[List[FieldInfo]]) extends ParametrizedTypeInfo(paramLists) {
    def genNew(argss: List[List[Term]]): Term =
      val constructorNoTypes = Select(New(Inferred(tpe)), primaryConstructor)
      val constructor =
        if (tpeTypeArgs eq Nil) constructorNoTypes
        else TypeApply(constructorNoTypes, tpeTypeArgs.map(Inferred(_)))
      argss.tail.foldLeft(Apply(constructor, argss.head))(Apply(_, _))
  }

  private case class NamedTupleInfo(tpe: TypeRepr, tupleTpe: TypeRepr, typeArgs: List[TypeRepr],
                                    override val paramLists: List[List[FieldInfo]]) extends ParametrizedTypeInfo(paramLists) {
    val isGeneric: Boolean = isGenericTuple(tupleTpe)

    def genNew(argss: List[List[Term]]): Term = {
      val args = argss.flatten
      if (isGeneric) {
        if (typeArgs eq Nil) enumOrModuleValueRef(TypeRepr.of[EmptyTuple])
        else {
          val arraySym = symbol("xs", arrayOfAnyTpe)
          val arrayRef = Ref(arraySym)
          val arrayValDef = ValDef(arraySym, new Some(Apply(newArrayOfAny, List(Literal(IntConstant(typeArgs.size))))))
          val assignments = args.map {
            val arrayUpdate = Select(arrayRef, defn.Array_update)
            var i = -1
            term =>
              i += 1
              Apply(arrayUpdate, List(Literal(IntConstant(i)), term))
          }
          val block = Block(arrayValDef :: assignments, arrayRef)
          val iArray = TypeApply(Select(block, asInstanceOfMethod), List(Inferred(iArrayOfAnyRefTpe)))
          TypeApply(Select(Apply(fromIArrayMethod, List(iArray)), asInstanceOfMethod), List(Inferred(tupleTpe)))
        }
      } else {
        val constructorNoTypes = Select(New(Inferred(tupleTpe)), tupleTpe.typeSymbol.primaryConstructor)
        Apply(TypeApply(constructorNoTypes, typeArgs.map(Inferred(_))), args)
      }
    }
  }

  private sealed trait RefKey

  private case class DecoderMethodKey(tpe: TypeRepr, isStringified: Boolean, useDiscriminator: Boolean, isOptional: Boolean = false) extends RefKey

  private case class EncoderMethodKey(tpe: TypeRepr, isStringified: Boolean, optWriteDiscriminator: Option[WriteDiscriminator],
                                      isOptional: Boolean = false) extends RefKey

  private case class EqualsMethodKey(tpe: TypeRepr) extends RefKey

  private case class NullValueKey(tpe: TypeRepr) extends RefKey

  private case class ClassTagValueKey(tpe: TypeRepr) extends RefKey

  private case class ScalaEnumValueKey(tpe: TypeRepr) extends RefKey

  private case class ScalaEnumNameKey(tpe: TypeRepr) extends RefKey

  private case class JavaEnumNameKey(tpe: TypeRepr) extends RefKey

  private case class MathContextValueKey(precision: Int) extends RefKey

  private case class WriteDiscriminator(fieldName: String, fieldValue: String) {
    def write(out: Expr[JsonWriter]): Expr[Unit] = '{
      ${genWriteConstantKey(fieldName, out)}
      ${genWriteConstantVal(fieldValue, out)}
    }
  }

  private case class ReadDiscriminator(refOpt: Option[Ref]) {
    def skip(in: Expr[JsonReader], name: String)(using Quotes): Expr[Unit] = refOpt match
      case None => '{ $in.skip() }
      case Some(ref) => '{
        if (${ref.asExpr.asInstanceOf[Expr[Boolean]]}) {
          ${Assign(ref, Literal(BooleanConstant(false))).asExpr}
          $in.skip()
        } else ${genDuplicatedKeyError(in, name)}
      }
  }

  private val stringTpe = defn.StringClass.typeRef
  private val booleanTpe = defn.BooleanClass.typeRef
  private val byteTpe = defn.ByteClass.typeRef
  private val shortTpe = defn.ShortClass.typeRef
  private val intTpe = defn.IntClass.typeRef
  private val longTpe = defn.LongClass.typeRef
  private val floatTpe = defn.FloatClass.typeRef
  private val doubleTpe = defn.DoubleClass.typeRef
  private val charTpe = defn.CharClass.typeRef
  private val anyRefTpe = defn.AnyRefClass.typeRef
  private val anyValTpe = defn.AnyValClass.typeRef
  private val unitTpe = defn.UnitClass.typeRef
  private val nullTpe = defn.NullClass.typeRef
  private val anyTpe = defn.AnyClass.typeRef
  private lazy val matchableTpe = TypeRepr.of[Matchable]
  private val wildcardBounds = TypeBounds(defn.NothingClass.typeRef, anyTpe)
  private val optionOfWildcardTpe = defn.OptionClass.typeRef.appliedTo(wildcardBounds)
  private val arrayOfWildcardTpe = defn.ArrayClass.typeRef.appliedTo(wildcardBounds)
  private val arrayOfAnyTpe = defn.ArrayClass.typeRef.appliedTo(anyTpe)
  private val iterableOfWildcardTpe = Symbol.requiredClass("scala.collection.Iterable").typeRef.appliedTo(wildcardBounds)
  private val iteratorOfWildcardTpe = Symbol.requiredClass("scala.collection.Iterator").typeRef.appliedTo(wildcardBounds)
  private val tupleTpe = Symbol.requiredClass("scala.Tuple").typeRef
  private val iArrayOfAnyRefTpe = TypeRepr.of[IArray[AnyRef]]
  private val iArrayOfAnyTpe = TypeRepr.of[IArray[Any]]
  private val decimal64Symbol = TypeRepr.of[Decimal64].dealias.typeSymbol // is the same for all units
  private val optSymbol = TypeRepr.of[Opt[Int]].typeSymbol
  private val namedTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.macros.named").typeRef
  private val stringifiedTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.macros.stringified").typeRef
  private val transientTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.macros.transient").typeRef
  private val jsonKeyCodecTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec").typeRef
  private val jsonValueCodecTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec").typeRef
  private val jsonReaderTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.core.JsonReader").typeRef
  private val jsonWriterTpe = Symbol.requiredClass("com.github.plokhotnyuk.jsoniter_scala.core.JsonWriter").typeRef
  private val newArray = Select(New(TypeIdent(defn.ArrayClass)), defn.ArrayClass.primaryConstructor)
  private val newArrayOfAny = TypeApply(newArray, List(Inferred(anyTpe)))
  private val fromIArrayMethod = Select.unique(Ref(Symbol.requiredModule("scala.runtime.TupleXXL")), "fromIArray")
  private val asInstanceOfMethod = anyTpe.typeSymbol.declaredMethod("asInstanceOf").head
  private val isInstanceOfMethod = anyTpe.typeSymbol.declaredMethod("isInstanceOf").head
  private val inferredKeyCodecs = new mutable.HashMap[TypeRepr, Option[Expr[JsonKeyCodec[?]]]]
  private val codecSymbol = jsonValueCodecTpe.typeSymbol
  private val keyCodecSymbol = jsonKeyCodecTpe.typeSymbol
  private val codecMakerSymbol = Symbol.requiredModule("com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker").moduleClass
  private val mirrorSymbol = Symbol.requiredClass("scala.deriving.Mirror")
  private lazy val subtypeSymbol = TypeRepr.of[Any <:< Any].typeSymbol
  private lazy val sameTypeSymbol = TypeRepr.of[Any =:= Any].typeSymbol
  private lazy val canEqualSymbol = TypeRepr.of[CanEqual[Any, Any]].typeSymbol
  private val nothingTpe = defn.NothingClass.typeRef
  private val tupleConsSymbol = Symbol.requiredClass("scala.*:")
  // Types of implicit arguments that are calls of methods
  private val restoredTypes = new mutable.HashMap[Term, TypeRepr]
  private var rootTpeOpt: Option[TypeRepr] = None
  // `T` for codecs of `T | Null`
  private var nonNullRootTpe: Option[TypeRepr] = None
  private val inferredValueCodecs = new mutable.HashMap[TypeRepr, Option[Expr[JsonValueCodec[?]]]]
  // Explanations of ambiguous or diverging implicit searches that are reported when derivation of nested classes is
  // turned off
  private val keyCodecSearchFailures = new mutable.HashMap[TypeRepr, String]
  private val valueCodecSearchFailures = new mutable.HashMap[TypeRepr, String]
  private val inferredOrderings = new mutable.HashMap[TypeRepr, Term]
  private val typeInfos = new mutable.HashMap[TypeRepr, TypeInfo]
  private val refs = new mutable.HashMap[RefKey, Term]
  private val defs = new mutable.ListBuffer[Definition]
  // Symbols of values that are defined outside the codec
  private val fieldSyms = new mutable.HashSet[Symbol]
  // Initial values for elements of the array with the rest of values that are defined outside the codec
  private val extraFields = new mutable.ListBuffer[Term]
  private lazy val extraFieldsSym = symbol("fs", TypeRepr.of[IArray[AnyRef]])
  // Decoders and encoders are local methods of `decodeValue` and `encodeValue` to be lifted into private methods of
  // the codec class, so they access private fields of the codec without captured parameters
  private var localDefs: mutable.ListBuffer[Definition] = scala.compiletime.uninitialized
  private var fieldNamesNum = 0
  private var freshNamesNum = 0
  // The codec method (`decodeValue` or `encodeValue`) that owns generated decoder or encoder methods
  private var localDefsOwner: Symbol = scala.compiletime.uninitialized

  // used by Scala 3.7+ only
  private lazy val toTupleMethod = Select.unique(Ref(Symbol.requiredModule("scala.NamedTuple")), "toTuple")

  private def fail(msg: String): Nothing = report.errorAndAbort(msg, Position.ofMacroExpansion)

  private def warn(msg: String): Unit = report.warning(msg, Position.ofMacroExpansion)

  private def typeArgs(tpe: TypeRepr): List[TypeRepr] = tpe match
    case AppliedType(_, typeArgs) => typeArgs.map(_.dealias)
    case _ => Nil

  @tailrec
  private def typeArg1(tpe: TypeRepr): TypeRepr = tpe match
    case AppliedType(_, typeArg1 :: _) => typeArg1.dealias
    case _: OrType => typeArg1(unionValueType(tpe))
    case _ => fail(s"Cannot get 1st type argument in '${tpe.show}'")

  private def typeArg2(tpe: TypeRepr): TypeRepr = tpe match
    case AppliedType(_, _ :: typeArg2 :: _) => typeArg2.dealias
    case _ => fail(s"Cannot get 2nd type argument in '${tpe.show}'")

  private def isTuple(tpe: TypeRepr): Boolean = tpe <:< tupleTpe

  private def isGenericTuple(tpe: TypeRepr): Boolean = !defn.isTupleClass(tpe.typeSymbol)

  // Borrowed from an amazing work of Aleksander Rainko:
  // https://github.com/arainko/ducktape/blob/8d779f0303c23fd45815d3574467ffc321a8db2b/ducktape/src/main/scala/io/github/arainko/ducktape/internal/Structure.scala#L253-L270
  // The quoted pattern is used only for types that need reduction because it drops `Null` without explicit nulls
  private def genericTupleTypeArgs(tpe: TypeRepr): List[TypeRepr] = tpe.dealias match
    case AppliedType(tycon, head :: tail :: Nil) if tycon.typeSymbol == tupleConsSymbol => head.dealias :: genericTupleTypeArgs(tail)
    case AppliedType(tycon, typeArgs) if defn.isTupleClass(tycon.typeSymbol) => typeArgs.map(_.dealias)
    case x if !(x <:< nullTpe) => x.asType match // `Nothing` and `Null` match with the pattern endlessly
      case '[head *: tail] => TypeRepr.of[head].dealias :: genericTupleTypeArgs(TypeRepr.of[tail])
      case _ => Nil
    case _ => Nil

  // Borrowed from an amazing work of Aleksander Rainko:
  // https://github.com/arainko/ducktape/blob/8d779f0303c23fd45815d3574467ffc321a8db2b/ducktape/src/main/scala/io/github/arainko/ducktape/internal/Structure.scala#L277-L295
  private def normalizeGenericTuple(typeArgs: List[TypeRepr]): TypeRepr =
    val size = typeArgs.size
    if (size > 0 && size <= 22) defn.TupleClass(size).typeRef.appliedTo(typeArgs)
    else typeArgs.foldRight(TypeRepr.of[EmptyTuple]) {
      val tupleCons = TypeRepr.of[*:]
      (curr, acc) => tupleCons.appliedTo(curr :: acc :: Nil)
    }

  private def isNamedTuple(tpe: TypeRepr): Boolean = tpe match
    case AppliedType(ntTpe, _) => ntTpe.dealias.typeSymbol.fullName == "scala.NamedTuple$.NamedTuple"
    case _ => false

  private def isNamedTupleOrSubtype(tpe: TypeRepr): Boolean = isNamedTuple(tpe) || isOpaque(tpe) && {
    val sTpe = opaqueDealias(tpe)
    isNamedTuple(sTpe) && tpe <:< sTpe
  }

  // Unions are excluded because their class symbol is for the common superclass
  private def isNonAbstractScalaClass(tpe: TypeRepr): Boolean = !isUnion(tpe) && tpe.classSymbol.fold(false) { sym =>
    val flags = sym.flags
    !(flags.is(Flags.Abstract) || flags.is(Flags.JavaDefined) || flags.is(Flags.Trait))
  }

  // Excludes `Decimal64`, `Opt`, `IArray`, and named tuples because they are parsed and serialized in a different way than their
  // underlying types. Intersections with opaque types, like `Int & Tagged[Int, Tag]`, are supported when one of the
  // underlying types is a subtype of the other
  private def isOpaque(tpe: TypeRepr): Boolean = tpe match
    case trTpe: TypeRef => trTpe.isOpaqueAlias
    case AppliedType(trTpe: TypeRef, _) =>
      trTpe.isOpaqueAlias && !isDecimal64(tpe) && !isOpt(tpe) && !isIArray(tpe) && !isNamedTuple(tpe)
    case AndType(left, right) =>
      val lTpe = left.dealias
      val rTpe = right.dealias
      (isOpaque(lTpe) || isOpaque(rTpe)) && {
        val slTpe = opaqueDealias(lTpe)
        val srTpe = opaqueDealias(rTpe)
        slTpe <:< srTpe || srTpe <:< slTpe
      }
    case _ => false

  @tailrec
  private def opaqueDealias(tpe: TypeRepr): TypeRepr =
    if (isOpaque(tpe)) opaqueDealias(tpe match {
      case trTpe: TypeRef => trTpe.translucentSuperType.dealias
      case AppliedType(trTpe: TypeRef, typeArgs) => trTpe.translucentSuperType.appliedTo(typeArgs).dealias
      case AndType(left, right) => underlyingSubtype(left.dealias, right.dealias)
    }) else tpe

  private def underlyingSubtype(tpe1: TypeRepr, tpe2: TypeRepr): TypeRepr =
    val sTpe1 = opaqueDealias(tpe1)
    val sTpe2 = opaqueDealias(tpe2)
    if (sTpe1 <:< sTpe2) sTpe1
    else sTpe2

  // Generated code canonizes parsed `Decimal64` values and casts serialized ones to their bits
  private def isDecimal64(tpe: TypeRepr): Boolean = tpe.dealias match
    case AppliedType(tycon, _) => tycon.typeSymbol == decimal64Symbol
    case _ => false

  private def isDecimal64OrSubtype(tpe: TypeRepr): Boolean = isDecimal64(tpe) || isOpaque(tpe) && {
    val sTpe = opaqueDealias(tpe)
    isDecimal64(sTpe) && tpe <:< sTpe
  }

  private def isOpt(tpe: TypeRepr): Boolean = tpe match
    case AppliedType(tycon, _) => tycon.typeSymbol == optSymbol
    case _ => false

  private def isOptOrSubtype(tpe: TypeRepr): Boolean = isOpt(tpe) || isOpaque(tpe) && {
    val sTpe = opaqueDealias(tpe)
    isOpt(sTpe) && tpe <:< sTpe
  }

  // Returns `A` for `Opt[A]` or its opaque subtypes, when values of `A` can be stored in `Opt`
  private def optValueType(tpe: TypeRepr): Option[TypeRepr] =
    if (isOptOrSubtype(tpe)) new Some(typeArg1(opaqueDealias(tpe))).filter(isSupportedByOpt)
    else None

  private def isSupportedByOpt(tpe: TypeRepr): Boolean =
    tpe <:< TypeRepr.of[AnyRef] || tpe <:< intTpe || tpe <:< longTpe || tpe <:< doubleTpe || tpe <:< booleanTpe ||
      tpe <:< floatTpe || tpe <:< byteTpe || tpe <:< shortTpe || tpe <:< charTpe || isDecimal64OrSubtype(tpe) ||
      isOpaqueReferenceOrSubtype(tpe)

  // `IArray` and named tuples don't have the `AnyRef` upper bound
  private def isOpaqueReferenceOrSubtype(tpe: TypeRepr): Boolean = tpe <:< iArrayOfAnyTpe || isNamedTupleOrSubtype(tpe)

  // Elements of new arrays have `0L` bits, which would be serialized as `0E-398`
  private def genDecimal64Bits[T: Type](x: Expr[T])(using Quotes): Expr[Long] = '{
    var bits = $x.asInstanceOf[Long]
    if (bits == 0L) bits = 0x31C0000000000000L
    bits
  }

  private def isTypeRef(tpe: TypeRepr): Boolean = tpe match
    case trTpe: TypeRef =>
      val typeSymbol = trTpe.typeSymbol
      typeSymbol.isTypeDef && typeSymbol.isAliasType
    case _ => false

  private def typeRefDealias(tpe: TypeRepr): TypeRepr = tpe match
    case trTpe: TypeRef => trTpe.translucentSuperType.dealias
    case _ => tpe

  private def isSealedClass(tpe: TypeRepr): Boolean = tpe.typeSymbol.flags.is(Flags.Sealed)

  private def hasSealedParent(tpe: TypeRepr): Boolean =
    isSealedClass(tpe) || tpe.baseClasses.exists(_.flags.is(Flags.Sealed))

  private def isConstType(tpe: TypeRepr): Boolean = tpe match
    case _: ConstantType => true
    case _ => false

  private def unionTypes(tpe: TypeRepr): List[TypeRepr] = tpe match
    case OrType(left, right) => unionTypes(left.dealias) ::: unionTypes(right.dealias)
    case _ => tpe :: Nil

  private def isUnion(tpe: TypeRepr): Boolean = tpe match
    case _: OrType => true
    case _ => false

  // Only unions of literals of the same type are supported, so each JSON value is unambiguously parsed to one of them
  private def isLiteralUnion(tpe: TypeRepr): Boolean = tpe match
    case _: OrType =>
      val types = unionTypes(tpe)
      val wTpe = types.head.widen
      types.forall(x => isConstType(x) && x.widen =:= wTpe)
    case _ => false

  private def isStringLiteralUnion(tpe: TypeRepr): Boolean = unionTypes(tpe).head.widen =:= stringTpe

  private def isEnumValue(tpe: TypeRepr): Boolean = tpe.termSymbol.flags.is(Flags.Enum)

  private def isEnumOrModuleValue(tpe: TypeRepr): Boolean = isEnumValue(tpe) || tpe.typeSymbol.flags.is(Flags.Module)

  // Uses the prefix of the type to avoid `this` references to enclosing traits, classes, and objects
  private def enumOrModuleValueRef(tpe: TypeRepr): Term = {
    val isEnum = isEnumValue(tpe)
    val sym =
      if (isEnum) tpe.termSymbol
      else tpe.typeSymbol.companionModule

    selectFrom(prefix(if (isEnum) tpe.dealias else tpe.baseType(tpe.typeSymbol)), sym)
  }

  @tailrec
  private def prefix(tpe: TypeRepr): Option[TypeRepr] = tpe match
    case TermRef(pre, _) => new Some(pre)
    case TypeRef(pre, _) => new Some(pre)
    case AppliedType(tycon, _) => prefix(tycon)
    case _ => None

  private def selectFrom(prefix: Option[TypeRepr], sym: Symbol): Term = prefix match
    case Some(pre) if pre.isSingleton => Ident(pre.select(sym).asInstanceOf[TermRef])
    case _ => Ref(sym)

  private def isOption(tpe: TypeRepr, types: List[TypeRepr]): Boolean = tpe <:< optionOfWildcardTpe &&
    (cfg.skipNestedOptionValues || !types.headOption.exists(_ <:< optionOfWildcardTpe))

  private def isNullable(tpe: TypeRepr): Boolean = unionTypes(tpe.dealias).exists(_ =:= nullTpe)

  // Returns types of the union without redundant ones, like `"A"` in `"A" | String`
  private def distinctUnionTypes(tpe: TypeRepr)(isRedundant: (TypeRepr, TypeRepr) => Boolean): ArrayBuffer[TypeRepr] =
    unionTypes(tpe.dealias).foldLeft(new ArrayBuffer[TypeRepr]) { (acc, x) =>
      if (!acc.exists(isRedundant(x, _))) acc.filterInPlace(!isRedundant(_, x)).addOne(x)
      acc
    }

  // Returns `true` if values of the 1st type can be serialized by the codec that is derived for the 2nd one without losing fields
  // that are defined in subclasses, and without failing on `null` values
  private def isCovered(tpe1: TypeRepr, tpe2: TypeRepr): Boolean =
    def isClassCovered(tpe1: TypeRepr, tpe2: TypeRepr): Boolean =
      val sym1 = tpe1.typeSymbol
      val sym2 = tpe2.typeSymbol
      sym1 == sym2 || {
        // Classes that extend ADT leaf classes aren't leaf classes of the ADT
        if (isSealedClass(tpe2)) {
          tpe1.baseClasses.forall(x => x == sym1 || x == sym2 || x.flags.is(Flags.Sealed) || !x.typeRef.derivesFrom(sym2))
        } else !isNonAbstractScalaClass(tpe2)
      }

    def isTypeCovered(tpe1: TypeRepr, tpe2: TypeRepr): Boolean = (tpe1, tpe2) match
      case (_: TypeBounds, _) | (_, _: TypeBounds) => tpe1 == tpe2
      case _ =>
        if (tpe1 =:= nullTpe || tpe2 =:= nullTpe) tpe1 =:= tpe2
        else tpe1 =:= nothingTpe || tpe1 <:< tpe2 && isClassCovered(tpe1, tpe2) && {
          val sym = tpe2.typeSymbol
          typeArgs(if (sym.isClassDef) tpe1.baseType(sym) else tpe1).corresponds(typeArgs(tpe2))(isCovered)
        }

    unionTypes(tpe1.dealias).forall(x => unionTypes(tpe2.dealias).exists(isTypeCovered(x, _)))

  // Returns `T` for `T | Null`, where `T` can be a union
  private def nonNullType(tpe: TypeRepr): Option[TypeRepr] =
    if (isNullable(tpe)) distinctUnionTypes(tpe)(isCovered).filterInPlace(x => !(x =:= nullTpe)).reduceLeftOption(OrType(_, _))
    else None

  // Returns `T` for unions where other types are redundant, like `List[T] | Seq[T]`
  private def singleUnionType(tpe: TypeRepr): Option[TypeRepr] = distinctUnionTypes(tpe)(isCovered) match
    case ArrayBuffer(tpe1) => new Some(tpe1)
    case _ => None

  // Fields are handled according to their types, so types like `Opt[T] | Opt[T]` are replaced by the remaining type
  private def fieldType(tpe: TypeRepr): TypeRepr = tpe.dealias match
    case _: OrType => singleUnionType(tpe).getOrElse(tpe)
    case _ => tpe

  private def unionValueType(tpe: TypeRepr): TypeRepr = singleUnionType(tpe).getOrElse(cannotFindValueCodecError(tpe))

  // Keys cannot be `null`, but `T | Null` is handled like `T` when they are the same type for the compiler
  private def unionKeyType(tpe: TypeRepr): TypeRepr =
    singleUnionType(nonNullType(tpe).filter(_ =:= tpe).getOrElse(tpe)).getOrElse(cannotFindKeyCodecError(tpe))

  // Returns `T` for `T | Null` and opaque types of it, when `T` is an array, but not a union of arrays
  private def nonNullArrayType(tpe: TypeRepr): Option[TypeRepr] = nonNullType(opaqueDealias(tpe)).filter { x =>
    !isUnion(x) && (x <:< arrayOfWildcardTpe || isIArray(x))
  }

  // Without explicit nulls the compiler doesn't distinguish `T` and `T | Null` in type arguments of found codecs
  private def haveSameNullability(tpe1: TypeRepr, tpe2: TypeRepr): Boolean =
    tpe1 == tpe2 || compareNullability(tpe1, tpe2, new mutable.HashSet)(_ == _)(_ =:= _)

  // Returns `true` if the 2nd type has `Null` in all places where the 1st one has it
  private def isNullAllowed(tpe1: TypeRepr, tpe2: TypeRepr): Boolean =
    tpe1 == tpe2 || compareNullability(tpe1, tpe2, new mutable.HashSet)(!_ || _)(_ <:< _)

  // Compares types that are the same for the compiler without explicit nulls. Each pair of types is compared once because types can
  // contain themselves, like recursive tuples
  private def compareNullability(tpe1: TypeRepr, tpe2: TypeRepr, visited: mutable.HashSet[(TypeRepr, TypeRepr)])
                                (f: (Boolean, Boolean) => Boolean)(compare: (TypeRepr, TypeRepr) => Boolean): Boolean =
    isWildcard(tpe1) || isWildcard(tpe2) || f(acceptsNull(tpe1), acceptsNull(tpe2)) && ((withoutNull(tpe1), withoutNull(tpe2)) match
      case types if types._1 == types._2 || !visited.add(types) => true
      case (AppliedType(tycon1, args1), AppliedType(tycon2, args2)) if tycon1 =:= tycon2 =>
        args1.corresponds(args2)(compareNullability(_, _, visited)(f)(compare))
      case (tpe1, tpe2) if isTuple(tpe1) && isTuple(tpe2) =>
        genericTupleTypeArgs(tpe1).corresponds(genericTupleTypeArgs(tpe2))(compareNullability(_, _, visited)(f)(compare))
      // The same unions, intersections, and refinements can be defined differently, so they are compared by the compiler
      case _ => compareMarked(tpe1, tpe2)(compare))

  private def compareMarked(tpe1: TypeRepr, tpe2: TypeRepr)(compare: (TypeRepr, TypeRepr) => Boolean): Boolean =
    val markedTpe1 = markNull(tpe1, new mutable.HashMap)
    val markedTpe2 = markNull(tpe2, new mutable.HashMap)
    markedTpe1 == tpe1 && markedTpe2 == tpe2 || compare(markedTpe1, markedTpe2)

  // A type that isn't related to other ones, so the compiler doesn't ignore it in unions, as `Null` without explicit nulls
  private lazy val nullMarkerTpe: TypeRepr =
    TypeLambda("N" :: Nil, _ => TypeBounds(nothingTpe, matchableTpe) :: Nil, _.param(0)).param(0)

  // Replaces `Null` by the marker type. Returns the provided type if it doesn't contain `Null`. Nested references of recursive
  // types to themselves are kept as is
  private def markNull(tpe: TypeRepr, markedTypes: mutable.HashMap[TypeRepr, TypeRepr]): TypeRepr = markedTypes.getOrElse(tpe, {
    def replace(types: List[TypeRepr])(f: List[TypeRepr] => TypeRepr): TypeRepr =
      val newTypes = types.map(markNull(_, markedTypes))
      if (newTypes == types) tpe
      else f(newTypes)

    markedTypes.update(tpe, tpe)
    val markedTpe = tpe match
      case TypeBounds(low, hi) => replace(low :: hi :: Nil)(types => TypeBounds(types.head, types.last))
      case _ => tpe.dealias match
        case OrType(left, right) => replace(left :: right :: Nil)(_.reduceLeft(OrType(_, _)))
        case AndType(left, right) => replace(left :: right :: Nil)(_.reduceLeft(AndType(_, _)))
        case AppliedType(tycon, typeArgs) => replace(typeArgs)(tycon.appliedTo)
        case Refinement(parentTpe, name, bounds: TypeBounds) =>
          replace(parentTpe :: bounds :: Nil)(types => Refinement(types.head, name, types.last))
        case x if x =:= nullTpe => nullMarkerTpe
        case _ => tpe
    markedTypes.update(tpe, markedTpe)
    markedTpe
  })

  // Returns the type without `Null` and redundant types of unions
  private def withoutNull(tpe: TypeRepr): TypeRepr = tpe.dealias match
    case x: OrType => nonNullType(x).orElse(singleUnionType(x)).getOrElse(x).dealias
    case x @ AndType(left, right) if acceptsNull(x) => AndType(withoutNull(left), withoutNull(right))
    case x => x

  // Opaque types don't have base types
  private def baseType(tpe: TypeRepr, sym: Symbol): TypeRepr =
    if (sym.isClassDef) tpe.baseType(sym)
    else tpe.dealias

  private def acceptsNull(tpe: TypeRepr): Boolean = tpe.dealias match
    case OrType(left, right) => acceptsNull(left) || acceptsNull(right)
    case AndType(left, right) => acceptsNull(left) && acceptsNull(right)
    case x => x =:= nullTpe || x =:= anyTpe || x =:= matchableTpe

  // Returns `true` if the 1st type is a subtype of the 2nd one with explicit nulls too, when it is known without them. Used for
  // type classes with variance, like `Decoder[T]` for `Decoder[T | Null]`, or `Encoder[Any]` for `Encoder[T | Null]`
  private def conformsWithNull(tpe1: TypeRepr, tpe2: TypeRepr): Boolean = conformsWithNull(tpe1, tpe2, new mutable.HashSet)

  private def conformsWithNull(tpe1: TypeRepr, tpe2: TypeRepr, visited: mutable.HashSet[(TypeRepr, TypeRepr)]): Boolean =
    tpe1 == tpe2 || (!acceptsNull(tpe1) || acceptsNull(tpe2)) && {
      val nonNullTpe1 = withoutNull(tpe1)
      val nonNullTpe2 = withoutNull(tpe2)
      (baseType(nonNullTpe1, nonNullTpe2.typeSymbol), nonNullTpe2) match
        case _ if !visited.add((nonNullTpe1, nonNullTpe2)) => true
        case (AppliedType(tycon1, typeArgs1), AppliedType(tycon2, typeArgs2)) if tycon1 =:= tycon2 =>
          typeArgs2.indices.forall { i =>
            def isSubtype(x: TypeRepr, y: TypeRepr): Boolean =
              tycon2.appliedTo(typeArgs2.updated(i, x)) <:< tycon2.appliedTo(typeArgs2.updated(i, y))

            if (isWildcard(typeArgs1(i)) || isWildcard(typeArgs2(i))) true
            else if (isSubtype(nothingTpe, anyTpe)) conformsWithNull(typeArgs1(i), typeArgs2(i), visited)
            else if (isSubtype(anyTpe, nothingTpe)) conformsWithNull(typeArgs2(i), typeArgs1(i), visited)
            else haveSameNullability(typeArgs1(i), typeArgs2(i))
          }
        case _ => !(nonNullTpe1 =:= nonNullTpe2) || compareMarked(tpe1, tpe2)(_ <:< _)
    }

  private def isWildcard(tpe: TypeRepr): Boolean = tpe match
    case _: TypeBounds => true
    case _ => false

  private def isIArray(tpe: TypeRepr): Boolean = tpe.typeSymbol.fullName == "scala.IArray$package$.IArray"

  // Extension methods of `IArray` box elements of these types, so their immutable arrays are cast to mutable ones
  @tailrec
  private def isStoredAsPrimitive(tpe: TypeRepr): Boolean =
    val sTpe = opaqueDealias(tpe.dealias)
    if (isOpt(sTpe)) isStoredAsPrimitive(typeArg1(sTpe))
    else isDecimal64(sTpe) || {
      val wTpe = unionTypes(sTpe).head.widen.dealias
      (wTpe =:= sTpe || isConstType(sTpe) || isLiteralUnion(sTpe)) && (wTpe =:= intTpe || wTpe =:= longTpe ||
        wTpe =:= doubleTpe || wTpe =:= booleanTpe || wTpe =:= floatTpe || wTpe =:= byteTpe || wTpe =:= shortTpe ||
        wTpe =:= charTpe)
    }

  private def isCollection(tpe: TypeRepr): Boolean =
    tpe <:< arrayOfWildcardTpe || isIArray(tpe) || tpe <:< iterableOfWildcardTpe || tpe <:< iteratorOfWildcardTpe

  // Codecs of collections, tuples, and Scala enumerations with ids are different for stringified values, so they are
  // generated by separated methods
  private def isStringifiable(tpe: TypeRepr): Boolean = isCollection(tpe) || isTuple(tpe) && !isNamedTuple(tpe) ||
    cfg.useScalaEnumValueId && tpe <:< TypeRepr.of[Enumeration#Value]

  private def isNonEmptyList(tpe: TypeRepr): Boolean = tpe <:< TypeRepr.of[::[?]]

  private def isBoxedPrimitive(tpe: TypeRepr): Boolean =
    tpe =:= TypeRepr.of[java.lang.Boolean] || tpe =:= TypeRepr.of[java.lang.Byte] ||
      tpe =:= TypeRepr.of[java.lang.Short] || tpe =:= TypeRepr.of[java.lang.Integer] ||
      tpe =:= TypeRepr.of[java.lang.Long] || tpe =:= TypeRepr.of[java.lang.Float] ||
      tpe =:= TypeRepr.of[java.lang.Double] || tpe =:= TypeRepr.of[java.lang.Character]

  private def isJavaEnum(tpe: TypeRepr): Boolean = tpe <:< TypeRepr.of[java.lang.Enum[?]]

  private def scalaCollectionCompanion(tpe: TypeRepr): Term =
    val typeSymbol = tpe.typeSymbol
    def isScalaCollection(s: Symbol) = s.fullName.startsWith("scala.collection.") 
    if (isScalaCollection(typeSymbol) || tpe.baseClasses.exists(isScalaCollection)) Ref(typeSymbol.companionModule)
    else fail(s"Unsupported type '${tpe.show}'. Please consider using a custom implicitly accessible codec for it.")

  private def scalaCollectionBuilder(tpe: TypeRepr, eTpe: TypeRepr): Term =
    TypeApply(Select.unique(scalaCollectionCompanion(tpe), "newBuilder"), List(Inferred(eTpe)))

  private  def scalaMapBuilder(tpe: TypeRepr, kTpe: TypeRepr, vTpe: TypeRepr): Term =
    TypeApply(Select.unique(scalaCollectionCompanion(tpe), "newBuilder"), List(Inferred(kTpe), Inferred(vTpe)))

  private def scalaCollectionEmpty(tpe: TypeRepr, eTpe: TypeRepr): Term =
    TypeApply(Select.unique(scalaCollectionCompanion(tpe), "empty"), List(Inferred(eTpe)))

  private def scalaMapEmpty(tpe: TypeRepr, kTpe: TypeRepr, vTpe: TypeRepr): Term =
    TypeApply(Select.unique(scalaCollectionCompanion(tpe), "empty"), Inferred(kTpe) :: Inferred(vTpe) :: Nil)

  private def scala2EnumerationObject(tpe: TypeRepr): Expr[Enumeration] = tpe match
    case TypeRef(eTpe, _) => Ref(eTpe.termSymbol).asExpr.asInstanceOf[Expr[Enumeration]]

  private def symbol(name: String, tpe: TypeRepr, flags: Flags = Flags.EmptyFlags): Symbol =
    Symbol.newVal(Symbol.spliceOwner, name, tpe, flags, Symbol.noSymbol)

  // An annotation for types which should be treated as inferred ones by capture checking of Scala 3. It is not
  // available in older versions of the standard library which cannot load `scala.caps.internal` without errors, so
  // its class is checked first using the class loader of macros that has the classpath of the compiled code
  private lazy val inferredAnnot: Option[Term] = {
    val isAvailable =
      try {
        Class.forName("scala.caps.internal$inferred", false, getClass.getClassLoader)
        true
      } catch {
        case _: ClassNotFoundException | _: LinkageError => false
      }
    if (!isAvailable) None
    else {
      val internal = Symbol.classSymbol("scala.caps.internal$")
      val cls = internal.typeMember("inferred")
      if (cls.isNoSymbol) None
      else new Some(Apply(Select(New(TypeIdent(cls)), cls.primaryConstructor), Nil))
    }
  }

  // Generates a block with a local mutable variable of an array that is initialized by `null` and passed to `body`
  // with a function that generates assignments of arrays to it. The type of the variable is annotated to be treated
  // as an inferred one by capture checking of Scala 3, to allow updates of the array in codecs which pass separation
  // checking. It should be called in the same context as other definitions of the generated method to have the same
  // owner for them
  private def withMutableArray[A: Type, T: Type](body: Quotes ?=> (Expr[Array[A]], Expr[Array[A]] => Expr[Unit]) => Expr[T])
                                                (using q: Quotes): Expr[T] = {
    val tpe = inferredAnnot.fold(TypeRepr.of[Array[A]])(annot => AnnotatedType(TypeRepr.of[Array[A]], annot))
    val owner = q.reflect.Symbol.spliceOwner.asInstanceOf[Symbol]
    val sym = Symbol.newVal(owner, freshName("a"), tpe, Flags.Mutable, Symbol.noSymbol)
    val ref = Ref(sym)
    Block(ValDef(sym, new Some('{ null.asInstanceOf[Array[A]] }.asTerm.changeOwner(sym))) :: Nil,
      body(ref.asExpr.asInstanceOf[Expr[Array[A]]], x => Assign(ref, x.asTerm).asExpr.asInstanceOf[Expr[Unit]]).asTerm)
      .asExpr.asInstanceOf[Expr[T]]
  }

  // Generates setting of the value of a holder that is an immutable array with one element. Holders are immutable
  // arrays to allow capturing by codecs which pass separation checking of Scala 3, so the value is copied from a new
  // array with one element using `System.arraycopy` that accepts arrays as objects
  private def genSetHolder[A: Type](holder: Expr[IArray[IArray[A]]], x: Expr[IArray[A]])(using Quotes): Expr[Unit] =
    '{ System.arraycopy(Array[IArray[A]]($x), 0, $holder, 0, 1) }

  // Fresh names cannot clash with `_<field>` names of read variables, like `_i_x` for `x` and `i_x` fields
  private def freshName(prefix: String): String =
    freshNamesNum += 1
    s"$prefix$$$freshNamesNum"

  private def checkRecursionInTypes(types: List[TypeRepr]): Unit = if (!cfg.allowRecursiveTypes) {
    val tpe = types.head
    val nestedTypes = types.tail
    val recursiveIdx = nestedTypes.indexOf(tpe)
    if (recursiveIdx >= 0) {
      val recTypes = nestedTypes.take(recursiveIdx + 1).map(_.show).reverse.mkString("'", "', '", "'")
      fail(s"Recursive type(s) detected: $recTypes. Please consider using a custom implicitly accessible codec for " +
        s"this type to control the level of recursion or turn on the '${Type.show[CodecMakerConfig]}.allowRecursiveTypes' " +
        "for the trusted input that will not exceed the thread stack size.")
    }
  }

  // Different empty values cannot be distinguished after parsing when all of them are serialized to JSON `null`
  private def checkEmptyValues(tpe: TypeRepr, nonNullTpe: TypeRepr, enclosingTypes: List[TypeRepr]): Unit = if (!cfg.encodingOnly) {
    // Value classes are serialized as their values, but custom codecs of opaque types and value classes can distinguish them
    @tailrec
    def hasEmptyValue(tpe: TypeRepr, valueClasses: List[TypeRepr]): Boolean =
      val sTpe = opaqueDealias(tpe)
      !(isOpaque(tpe) && findImplicitValueCodec(tpe).isDefined) &&
        !((isOpaque(tpe) || (valueClasses ne Nil)) && findImplicitValueCodec(sTpe).isDefined) &&
        (sTpe <:< optionOfWildcardTpe || isOptOrSubtype(sTpe) || (valueClasses ne Nil) && isNullable(sTpe) ||
          findImplicitValueCodec(sTpe).isEmpty && isValueClass(sTpe) && !valueClasses.contains(sTpe) &&
            hasEmptyValue(valueClassValueType(sTpe), sTpe :: valueClasses))

    val ambiguousTpe =
      if (hasEmptyValue(nonNullTpe, Nil)) new Some(tpe)
      else enclosingTypes.dropWhile(x => !(x <:< optionOfWildcardTpe) && isValueClass(x)) match
        case optTpe :: types if isOption(optTpe, types) => new Some(optTpe)
        case _ => None
    ambiguousTpe.foreach { x =>
      fail(s"Cannot distinguish different empty values of '${x.show}' in JSON. Please consider using a type with only one " +
        "empty value or a custom implicitly accessible codec for it.")
    }
  }

  private def summonOrdering(tpe: TypeRepr): Term = inferredOrderings.getOrElseUpdate(tpe, {
    val orderingTpeApplied = TypeRepr.of[Ordering].appliedTo(tpe)
    Implicits.search(orderingTpeApplied) match
      case s: ImplicitSearchSuccess => s.tree
      case _ => fail(s"Can't summon '${orderingTpeApplied.show}'")
  })

  private def summonClassTag(tpe: TypeRepr): Term =
    val refKey = new ClassTagValueKey(tpe)
    refs.getOrElseUpdate(refKey, {
      val classTagTpeApplied = TypeRepr.of[ClassTag].appliedTo(tpe)
      Implicits.search(classTagTpeApplied) match
        case s: ImplicitSearchSuccess => addField(s"ct${refs.size}", classTagTpeApplied, s.tree)
        case _ => fail(s"Can't summon '${classTagTpeApplied.show}'")
    })

  // Implicit value codecs aren't used for the root type, including its aliases and unions with redundant types, because the codec that is
  // being defined can be found for them. Without explicit nulls `T` and `T | Null` are the same types for the compiler
  private def isRootType(tpe: TypeRepr): Boolean =
    rootTpeOpt.exists(x => x =:= tpe && (hasExplicitNulls || haveSameNullability(x, tpe)))

  private def findImplicitKeyCodec(tpe: TypeRepr): Option[Expr[JsonKeyCodec[?]]] = inferredKeyCodecs.getOrElseUpdate(tpe, {
    Implicits.search(jsonKeyCodecTpe.appliedTo(tpe)) match
      case s: ImplicitSearchSuccess => new Some(s.tree.asExpr.asInstanceOf[Expr[JsonKeyCodec[?]]])
      case _: NoMatchingImplicits => None
      case f: AmbiguousImplicits => cannotUseImplicitError(TypeRepr.of[JsonKeyCodec[?]], tpe, f.explanation)
      case f: ImplicitSearchFailure =>
        keyCodecSearchFailures.update(tpe, f.explanation)
        None
  })

  private def cannotUseImplicitError(codecTpe: TypeRepr, tpe: TypeRepr, cause: String): Nothing =
    fail(s"Cannot use an implicit '${codecTpe.show}' for '${tpe.show}': $cause.")

  private lazy val hasExplicitNulls: Boolean = !(nullTpe <:< stringTpe)

  // Available since Scala 3.7
  private lazy val searchIgnoringMethod: Option[java.lang.reflect.Method] =
    Implicits.getClass.getMethods.find(m => m.getName == "searchIgnoring" && m.getParameterCount == 2)

  private def searchIgnoring(tpe: TypeRepr, ignored: List[Symbol]): ImplicitSearchResult = searchIgnoringMethod match
    case Some(method) if ignored ne Nil => method.invoke(Implicits, tpe, ignored).asInstanceOf[ImplicitSearchResult]
    case _ => Implicits.search(tpe)

  // A found implicit value that has other nullability than the required one
  private case class NullabilityMismatch(tree: Term, foundTpe: TypeRepr)

  // A type, type arguments, and parameter types with arguments of the found implicit value where `Null` dropped by the compiler is
  // restored
  private case class RestoredImplicit(tpe: TypeRepr, typeArgs: List[TypeRepr], args: List[List[(TypeRepr, Term)]])

  // Types of arguments that replace references to parameters of a method or a generic type
  private case class ParamTypes(binder: TypeRepr, types: collection.IndexedSeq[TypeRepr])

  // Returns the original call for inline implicits
  private def implicitCall(tree: Term): Term = tree match
    case Inlined(Some(call: Term), _, _) => call
    case _ => tree

  @tailrec
  private def implicitSymbol(tree: Tree): Symbol = tree match
    case Apply(fun, _) => implicitSymbol(fun)
    case TypeApply(fun, _) => implicitSymbol(fun)
    case _ => tree.symbol

  @tailrec
  private def hasTypeArgs(tree: Tree): Boolean = tree match
    case _: TypeApply => true
    case Apply(fun, _) => hasTypeArgs(fun)
    case _ => false

  @tailrec
  private def argLists(tree: Tree, acc: List[List[Term]]): List[List[Term]] = tree match
    case Apply(fun, args) => argLists(fun, args :: acc)
    case _ => acc

  private def isImplicit(sym: Symbol): Boolean = sym.flags.is(Flags.Given) || sym.flags.is(Flags.Implicit)

  @tailrec
  private def findOwner(sym: Symbol)(p: Symbol => Boolean): Option[Symbol] =
    if (sym.isNoSymbol) None
    else if (p(sym)) new Some(sym)
    else findOwner(sym.owner)(p)

  // Returns `true` for definitions that contain the `make` call, like the implicit codec that is being defined, including implicit
  // objects and generic `given ... with` definitions, that have a class with the same name
  private def isEnclosing(sym: Symbol): Boolean =
    val moduleClass = sym.moduleClass
    findOwner(Symbol.spliceOwner) { x =>
      x == sym || x == moduleClass || x.isClassDef && sym.flags.is(Flags.Given) && x.name == sym.name && x.owner == sym.owner
    }.isDefined

  // Returns `true` for codecs that can be instances of the class that contains the `make` call and is a codec for the same type.
  // Codecs that are defined in this class are never treated as its instances
  private def isEnclosingCodec(sym: Symbol, tpe: TypeRepr): Boolean = isEnclosing(sym) ||
    findOwner(Symbol.spliceOwner) { x =>
      x.isClassDef && codecValueType(x.typeRef).exists(y => y =:= tpe && haveSameNullability(y, tpe))
    }.exists(x => findOwner(sym)(_ == x).isEmpty)

  @tailrec
  private def resultType(tpe: TypeRepr): TypeRepr = tpe match
    case MethodType(_, _, resTpe) => resultType(resTpe)
    case ByNameType(resTpe) => resultType(resTpe)
    case _ => tpe

  private def isInferred(tpe: TypeRepr): Boolean = !(tpe =:= nothingTpe)

  // Returns the type of the type member, like `T` in `m.T` or in a refinement of the provided type
  private def memberType(tpe: TypeRepr, name: String): Option[TypeRepr] =
    val sym = tpe.widen.typeSymbol.typeMember(name)
    if (sym.isNoSymbol) None
    else new Some(tpe.select(sym).dealias)

  // Sets type arguments of a generic implicit by matching of its declared type with the provided one, like `A` to `String` for
  // `List[A | Null]` and `List[String | Null]`, or to `String | Null` when `useNullForUnion` is `true`
  private def inferTypeArgs(declaredTpe: TypeRepr, tpe: TypeRepr, typeArgs: ArrayBuffer[TypeRepr], useNullForUnion: Boolean): Unit =
    def inferAll(declaredTypes: List[TypeRepr], types: List[TypeRepr]): Unit = declaredTypes.corresponds(types) { (x, y) =>
      inferTypeArgs(x, y, typeArgs, useNullForUnion)
      true
    }

    declaredTpe.dealias match
      case x: OrType =>
        val tpe1 =
          if (useNullForUnion || !isNullable(x)) tpe
          else nonNullType(tpe).getOrElse(tpe)
        nonNullType(x).orElse(singleUnionType(x)).foreach(inferTypeArgs(_, tpe1, typeArgs, useNullForUnion))
      case ParamRef(_: PolyType, i) => if (!isNullable(typeArgs(i))) typeArgs(i) = tpe
      // The compiler matches `F[A]` with the last type arguments, like `F` to `[X] =>> Either[String, X]` for `Either[String, Int]`
      case AppliedType(tycon1: ParamRef, args1) =>
        val size = args1.size
        (tpe match
          case AppliedType(_, args2) if args2.size == size => tpe
          case _ => tpe.dealias) match
          case AppliedType(tycon2, args2) if args2.size >= size =>
            val (otherArgs, lastArgs) = args2.splitAt(args2.size - size)
            val tycon =
              if (otherArgs eq Nil) tycon2
              else TypeLambda(args1.indices.map(i => s"X$i").toList, _ => args1.map(_ => TypeBounds.empty),
                x => tycon2.appliedTo(otherArgs ::: args1.indices.map(x.param).toList))
            inferTypeArgs(tycon1, tycon, typeArgs, useNullForUnion)
            inferAll(args1, lastArgs)
          case _ =>
      case AppliedType(tycon1, args1) => (if (isUnion(tpe.dealias)) withoutNull(tpe) else tpe.dealias) match
        case AppliedType(tycon2, args2) if tycon1 =:= tycon2 => inferAll(args1, args2)
        case tpe2 => genericTupleTypeArgs(tpe2) match
          case head :: tail if tycon1.typeSymbol == tupleConsSymbol =>
            inferAll(args1, head :: tail.foldRight(TypeRepr.of[EmptyTuple])((x, acc) => tycon1.appliedTo(x :: acc :: Nil)) :: Nil)
          case typeArgs => if (defn.isTupleClass(tycon1.typeSymbol)) inferAll(args1, typeArgs)
      case Refinement(parentTpe, name, TypeBounds(_, memberTpe)) =>
        inferTypeArgs(parentTpe, tpe.baseType(parentTpe.typeSymbol), typeArgs, useNullForUnion)
        memberType(tpe, name).foreach(inferTypeArgs(memberTpe, _, typeArgs, useNullForUnion))
      case _ =>

  // Sets type arguments that aren't used in the declared type of a generic implicit by matching of its parameter and argument types
  private def inferTypeArgsFromArg(paramTpe: TypeRepr, argTpe: TypeRepr, typeArgs: ArrayBuffer[TypeRepr]): Unit =
    val tpe = paramTpe.dealias
    tpe match
      case _: Refinement => inferTypeArgs(tpe, argTpe, typeArgs, false)
      case _ => if (tpe.typeSymbol.isClassDef) inferTypeArgs(tpe, argTpe.baseType(tpe.typeSymbol), typeArgs, false)

  // Implicits for any type, like `given [A](using Names[A]): JsonValueCodec[A]`, use `T` instead of `T | Null` when `useNullForAny`
  // is `false`, or when bounds of `A` don't allow `Null`
  private def inferTypeArgsFromResult(polyTpe: PolyType, requiredTpe: TypeRepr, useNullForAny: Boolean,
                                      useNullForUnion: Boolean): ArrayBuffer[TypeRepr] =
    val typeArgs = new ArrayBuffer[TypeRepr]
    polyTpe.paramTypes.foreach(_ => typeArgs.addOne(nothingTpe))
    (resultType(polyTpe.resType).baseType(requiredTpe.typeSymbol), requiredTpe) match
      case (AppliedType(_, (x @ ParamRef(_, i)) :: Nil), AppliedType(_, y :: Nil))
        if !(useNullForAny && allowsNull(polyTpe.paramBounds(i))) =>
        inferTypeArgs(x, nonNullType(y).getOrElse(y), typeArgs, useNullForUnion)
      case (x, _) => inferTypeArgs(x, requiredTpe, typeArgs, useNullForUnion)
    // Type parameters can be used in bounds of other ones only, like `V` in `[K, V, M <: Map[K, V]]`
    typeArgs.indices.foreach { i =>
      if (isInferred(typeArgs(i))) inferTypeArgsFromArg(polyTpe.paramBounds(i).hi, typeArgs(i), typeArgs)
    }
    typeArgs

  private def allowsNull(bounds: TypeBounds): Boolean =
    isNullable(bounds.low) || acceptsNull(bounds.hi)

  // Returns `true` for inline codecs that are expanded to calls of `JsonCodecMaker` methods only
  @tailrec
  private def isMakeCall(tree: Tree): Boolean = tree match
    case Inlined(Some(call), _, body) => implicitSymbol(call).owner == codecMakerSymbol || isMakeCall(body)
    case Inlined(_, _, body) => isMakeCall(body)
    case Typed(x, _) => isMakeCall(x)
    case _ => false

  // Returns `true` for implicits for any type, like `given [A]: JsonValueCodec[A]`
  private def isImplicitForAny(tree: Term): Boolean = implicitFun(tree) match
    case TypeApply(fun, _) => isForAny(fun.tpe.widen)
    case _ => false

  private def isForAny(tpe: TypeRepr): Boolean = tpe match
    case polyTpe: PolyType => codecValueType(resultType(polyTpe.resType)) match
      case Some(_: ParamRef) => true
      case _ => false
    case _ => false

  // Returns `T` for `JsonValueCodec[T]` and its subtypes
  private def codecValueType(tpe: TypeRepr): Option[TypeRepr] = tpe.baseType(codecSymbol) match
    case AppliedType(_, valueTpe :: _) => new Some(valueTpe)
    case _ => None

  // Replaces references to parameters by types of passed arguments, like `m` in `m.T`
  private def replaceParams(tpe: TypeRepr, paramTypes: List[ParamTypes]): TypeRepr = tpe match
    case ParamRef(binder, i) => paramTypes.find(x => x.binder == binder && i < x.types.size).fold(tpe)(_.types(i))
    case x: TypeRef => x.qualifier match
      case q: ParamRef => replaceParams(q, paramTypes) match
        case _: ParamRef => x
        case q1 => q1.select(x.typeSymbol).dealias
      case _ => x
    case AppliedType(tycon, typeArgs) => replaceParams(tycon, paramTypes).appliedTo(typeArgs.map(replaceParams(_, paramTypes)))
    case OrType(left, right) => OrType(replaceParams(left, paramTypes), replaceParams(right, paramTypes))
    case AndType(left, right) => AndType(replaceParams(left, paramTypes), replaceParams(right, paramTypes))
    case Refinement(parentTpe, name, TypeBounds(low, hi)) =>
      Refinement(replaceParams(parentTpe, paramTypes), name, TypeBounds(replaceParams(low, paramTypes), replaceParams(hi, paramTypes)))
    case _ => tpe

  // Stable references are kept as is to select type members from them
  private def argType(arg: Term): TypeRepr = implicitCall(arg) match
    case x @ (_: Apply | _: TypeApply) => restoredTypes.getOrElseUpdate(x, restoreImplicit(x, None, true, false).tpe)
    case x => x.tpe

  // Without explicit nulls the compiler drops `Null` from inferred type arguments and types of method calls, so they are restored
  // from the declared type of the found implicit value, the required type, and types of passed arguments
  private def restoreImplicit(tree: Term, requiredTpe: Option[TypeRepr], useNullForAny: Boolean,
                              useNullForUnion: Boolean): RestoredImplicit =
    val fun = implicitFun(tree)
    val argss = argLists(tree, Nil)
    var restoredTypeArgs: List[TypeRepr] = Nil
    val declaredTpe = fun match
      case TypeApply(x, compilerTypeArgs) => x.tpe.widen match
        case polyTpe: PolyType =>
          val compilerTypes = new ArrayBuffer[TypeRepr]
          compilerTypeArgs.foreach(x => compilerTypes.addOne(x.tpe))
          val typeArgs = requiredTpe.fold(compilerTypes.map(_ => nothingTpe)) {
            inferTypeArgsFromResult(polyTpe, _, useNullForAny, useNullForUnion)
          }
          val otherTypeArgs = compilerTypes.clone()

          @tailrec
          def inferFromArgs(tpe: TypeRepr, argss: List[List[Term]]): Unit = tpe match
            case MethodType(_, paramTypes, resTpe) if argss ne Nil =>
              paramTypes.corresponds(argss.head) { (paramTpe, arg) =>
                if (isImplicit(implicitSymbol(implicitCall(arg)))) {
                  inferTypeArgsFromArg(resultType(paramTpe), argType(arg), otherTypeArgs)
                }
                true
              }
              inferFromArgs(resTpe, argss.tail)
            case _ =>

          // Only `Null` can differ from types that were inferred by the compiler
          def isRestored(tpe: TypeRepr, i: Int): Boolean = isInferred(tpe) && tpe =:= compilerTypes(i)

          if (!typeArgs.indices.forall(i => isRestored(typeArgs(i), i))) inferFromArgs(polyTpe.resType, argss)
          restoredTypeArgs = typeArgs.indices.map { i =>
            if (isRestored(typeArgs(i), i)) typeArgs(i)
            else if (isRestored(otherTypeArgs(i), i)) otherTypeArgs(i)
            else compilerTypes(i)
          }.toList
          polyTpe.appliedTo(restoredTypeArgs)
        case _ => fun.tpe.widen
      case _ => fun.tpe.widen
    val args = new mutable.ListBuffer[List[(TypeRepr, Term)]]

    @tailrec
    def loop(tpe: TypeRepr, argss: List[List[Term]], replacements: List[ParamTypes]): TypeRepr = tpe match
      case methodTpe @ MethodType(_, paramTypes, resTpe) if argss ne Nil =>
        val newReplacements = new ParamTypes(methodTpe, argss.head.map(argType).toIndexedSeq) :: replacements
        args.addOne(paramTypes.lazyZip(argss.head).map((x, arg) => (replaceParams(resultType(x), newReplacements).dealias, arg)))
        loop(resTpe, argss.tail, newReplacements)
      case _ => replaceParams(resultType(tpe), replacements)

    val tpe = loop(declaredTpe, argss, Nil)
    new RestoredImplicit(tpe, restoredTypeArgs, args.toList)

  // Compares nullability of the found implicit value and implicit arguments that were passed to it with required ones, because
  // without explicit nulls the compiler doesn't distinguish `T` and `T | Null`. Returns the implicit value that can be used for the
  // required type
  private def checkNullability(tree: Term, requiredTpe: TypeRepr): Either[NullabilityMismatch, Term] =
    if (hasExplicitNulls) new Right(tree)
    else if (requiredTpe.derivesFrom(keyCodecSymbol)) {
      if (requiredTpe.derivesFrom(codecSymbol)) checkKeyAndValueCodec(tree, requiredTpe.baseType(codecSymbol))
      else new Right(tree) // keys cannot be `null`
    } else if (isEvidence(requiredTpe)) checkEvidence(tree, requiredTpe)
    else {
      val call = implicitCall(tree)
      val requiredTpeOpt = new Some(requiredTpe)
      val found1 = restoreImplicit(call, requiredTpeOpt, true, false)
      val result1 = checkNullability(found1, tree, call, requiredTpe)
      if (result1.isRight || !hasTypeArgs(call)) result1
      else {
        val found2 = restoreImplicit(call, requiredTpeOpt, true, true)
        val result2 =
          if (found2 == found1) result1
          else checkNullability(found2, tree, call, requiredTpe)
        if (result2.isRight) result2
        else {
          val found3 = restoreImplicit(call, requiredTpeOpt, false, false)
          if (found3 == found1) result1
          else checkNullability(found3, tree, call, requiredTpe)
        }
      }
    }

  // Codecs for keys and values of `T | Null` are accepted for `T`, because they support all its values
  private def checkKeyAndValueCodec(tree: Term, requiredTpe: TypeRepr): Either[NullabilityMismatch, Term] =
    checkNullability(tree, requiredTpe) match
      case Left(x) if (x.tree eq implicitCall(tree)) && isNullAllowed(requiredTpe, x.foundTpe) => new Right(tree)
      case x => x

  // Returns `true` for instances that relate types only, and don't depend on values
  private def isEvidence(tpe: TypeRepr): Boolean =
    val sym = tpe.typeSymbol
    sym == subtypeSymbol || sym == sameTypeSymbol || sym == canEqualSymbol

  // Type arguments of found evidences are inferred by the compiler, so types that should be related by them are compared instead
  private def checkEvidence(tree: Term, requiredTpe: TypeRepr): Either[NullabilityMismatch, Term] =
    val isValid = requiredTpe.dealias match
      case AppliedType(tycon, tpe1 :: tpe2 :: Nil) =>
        val sym = tycon.typeSymbol
        // `Null <:< A` is used to accept only types that can be `null` without explicit nulls
        sym == canEqualSymbol || (if (sym == sameTypeSymbol) haveSameNullability(tpe1, tpe2)
        else tpe1 =:= nullTpe || conformsWithNull(tpe1, tpe2))
      case _ => true
    if (isValid) new Right(tree)
    else {
      val call = implicitCall(tree)
      new Left(new NullabilityMismatch(call, call.tpe.widen))
    }

  // Returns the codec for `T` that was passed to the found codec for `T | Null`, like `given [A](using JsonValueCodec[A]):
  // JsonValueCodec[A | Null]`. The compiler selected it for exactly the required type
  private def findPassedCodec(found: RestoredImplicit, foundTpe: TypeRepr, requiredTpe: TypeRepr): Option[Term] =
    if (requiredTpe.typeSymbol == codecSymbol && isNullable(typeArg1(foundTpe)) && !acceptsNull(typeArg1(requiredTpe))) {
      found.args.iterator.flatten.collectFirst(Function.unlift { (paramTpe, arg) =>
        if (paramTpe =:= requiredTpe && haveSameNullability(paramTpe, requiredTpe)) checkNullability(arg, requiredTpe).toOption
        else None
      })
    } else None

  private def checkNullability(found: RestoredImplicit, tree: Term, call: Term,
                               requiredTpe: TypeRepr): Either[NullabilityMismatch, Term] =
    @tailrec
    def haveSameMembers(tpe: TypeRepr): Boolean = tpe match
      case Refinement(parentTpe, name, TypeBounds(low, hi)) =>
        // Instances of `Mirror` are generated by the compiler, and they never exist for `T | Null`
        (!(low =:= hi) || (if (tpe.derivesFrom(mirrorSymbol)) !isNullable(hi)
        else memberType(argType(call), name).forall(haveSameNullability(hi, _)))) && haveSameMembers(parentTpe)
      case _ => true

    val requiredSymbol = requiredTpe.typeSymbol
    val requiredBaseTpe = baseType(requiredTpe, requiredSymbol)
    val callTpe = baseType(call.tpe.widen, requiredSymbol)
    val restoredTpe = baseType(found.tpe, requiredSymbol)
    // Nullability is unknown when the declared type cannot be restored, so it is treated as not supporting `null` values
    val foundTpe =
      if (restoredTpe =:= callTpe) restoredTpe
      else callTpe
    if (conformsWithNull(foundTpe, requiredBaseTpe) && haveSameMembers(requiredTpe)) {
      var mismatch: Option[NullabilityMismatch] = None
      var isChanged = false
      val args = found.args.map(_.map { case (paramTpe, arg) =>
        if (mismatch.isEmpty && (paramTpe.typeSymbol == codecSymbol || isImplicit(implicitSymbol(implicitCall(arg))) ||
          paramTpe.derivesFrom(mirrorSymbol))) {
          checkNullability(arg, paramTpe) match
            case Right(newArg) =>
              if (newArg ne arg) isChanged = true
              newArg
            case Left(x) =>
              mismatch = new Some(x)
              arg
        } else arg
      })
      val isInline = call ne tree
      val fun = implicitFun(call) match
        case TypeApply(x, compilerTypeArgs) if isInline =>
          val typeArgs = compilerTypeArgs.map(_.tpe)
          if (mismatch.isEmpty) mismatch = findSummonedMismatch(tree, typeArgs, found)
          if (!typeArgs.corresponds(found.typeArgs)(haveSameNullability)) isChanged = true
          TypeApply(x, found.typeArgs.map(x => Inferred(x)))
        case x => x
      mismatch.toLeft {
        // Inline implicits are already expanded for types without `Null`, so they are replaced by calls that will be expanded again
        if (isChanged) args.foldLeft(fun)(Apply(_, _))
        else tree
      }
    } else findPassedCodec(found, foundTpe, requiredTpe).toRight(new NullabilityMismatch(call, foundTpe))

  // Checks implicits that are summoned in the code of the inline implicit for its type arguments. The expanded code has only found
  // implicits, so their required types are restored from types of the found ones
  private def findSummonedMismatch(tree: Term, compilerTypeArgs: List[TypeRepr],
                                   found: RestoredImplicit): Option[NullabilityMismatch] =
    val typeArgPairs = compilerTypeArgs.zip(found.typeArgs)
    val nullableTypeArgs = typeArgPairs.filter((x, y) => !haveSameNullability(x, y))
    val definedSymbols = new mutable.HashSet[Symbol]
    var mismatch: Option[NullabilityMismatch] = None

    // Returns `T | Null` if both `T` and `T | Null` are type arguments, because they are the same for the compiler
    def restoreTypeArg(tpe: TypeRepr): Option[TypeRepr] =
      nullableTypeArgs.find(_._1 =:= tpe).orElse(typeArgPairs.find(_._1 =:= tpe)).map(_._2)

    // Returns the type with all restored type arguments, and types with only one of them because others can be explicitly defined
    // in the code, like `String` in `Map[String, A]`. The result is empty when the type doesn't depend on type arguments
    def restoreTypeArgs(tpe: TypeRepr): List[TypeRepr] = tpe match
      case _: TypeBounds => Nil
      case _ => restoreTypeArg(tpe) match
        case Some(x) => x :: Nil
        case _ => tpe.dealias match
          case AppliedType(tycon, args) =>
            val newArgs = args.map(restoreTypeArgs)
            val types = newArgs.indices.toList.flatMap(i => newArgs(i).map(x => tycon.appliedTo(args.updated(i, x))))
            if (types.size < 2) types
            else tycon.appliedTo(args.lazyZip(newArgs).map((x, xs) => xs.headOption.getOrElse(x))) :: types
          case _ => Nil

    // Type classes with variance can be found for other types, like `Encoder[Any]` for `Encoder[T | Null]`
    def requiredTypes(foundTpe: TypeRepr): List[TypeRepr] = restoreTypeArgs(foundTpe) match
      case Nil => foundTpe match
        case AppliedType(tycon, _ :: Nil) =>
          nullableTypeArgs.collect { case (x, y) if foundTpe <:< tycon.appliedTo(x) => tycon.appliedTo(y) }
        case _ => Nil
      case types => types

    // Passed implicits are already checked, but the same ones can be summoned for other types
    def isPassed(sym: Symbol, requiredTpe: TypeRepr): Boolean = found.args.exists(_.exists { (paramTpe, arg) =>
      implicitSymbol(implicitCall(arg)) == sym && typeArgs(requiredTpe).corresponds(typeArgs(paramTpe))(isCovered)
    })

    def findMismatch(arg: Term): Option[NullabilityMismatch] =
      val call = implicitCall(arg)
      val argTpe = call.tpe.widen
      // Instances of `Mirror` are generated by the compiler, and they never exist for `T | Null`
      if (argTpe.derivesFrom(mirrorSymbol)) {
        memberType(argTpe, "MirroredMonoType").flatMap(restoreTypeArg).filter(isNullable)
          .map(_ => new NullabilityMismatch(call, argTpe))
      } else {
        val foundTypes =
          if (argTpe.derivesFrom(codecSymbol)) argTpe.baseType(codecSymbol) :: Nil
          else argTpe :: argTpe.baseClasses.map(argTpe.baseType)
        foundTypes.iterator.map(x => (x, requiredTypes(x))).find(_._2 ne Nil).flatMap { (foundTpe, types) =>
          if (types.exists(isPassed(implicitSymbol(call), _))) None
          else {
            val mismatches = types.map { requiredTpe =>
              checkNullability(arg, requiredTpe) match
                case Right(x) =>
                  if (x eq arg) None
                  else new Some(new NullabilityMismatch(call, foundTpe)) // cannot be replaced in the expanded code
                case Left(x) => new Some(x)
            }
            mismatches.find(_.isEmpty).getOrElse(mismatches.head)
          }
        }
      }

    // Implicit conversions aren't summoned for type arguments, but they can have summoned implicits as arguments
    def isConversion(sym: Symbol): Boolean = sym.paramSymss.exists(_.exists(x => x.isTerm && !isImplicit(x)))

    def isSummoned(x: Term): Boolean =
      val sym = implicitSymbol(implicitCall(x))
      (x ne tree) && (isImplicit(sym) && !definedSymbols.contains(sym) && !isConversion(sym) ||
        x.tpe.widen.derivesFrom(mirrorSymbol))

    new TreeTraverser {
      override def traverseTree(x: Tree)(owner: Symbol): Unit = if (mismatch.isEmpty) x match
        case Inlined(Some(call), _, _) if implicitSymbol(call).owner == codecMakerSymbol => // will be expanded again if required
        case x: Term if isSummoned(x) => mismatch = findMismatch(x)
        case x: Definition =>
          definedSymbols.add(x.symbol)
          super.traverseTree(x)(owner)
        case _ => super.traverseTree(x)(owner)
    }.traverseTree(tree)(Symbol.spliceOwner)
    mismatch

  @tailrec
  private def implicitFun(tree: Term): Term = tree match
    case Apply(fun, _) => implicitFun(fun)
    case _ => tree

  // Returns implicits that can be used for the required type and are members of the class or object with the provided type
  private def findImplicitMembers(ownerTpe: TypeRepr, requiredTpe: TypeRepr, ignoreForAny: Boolean): List[Symbol] =
    val owner = ownerTpe.typeSymbol

    def isAccessible(sym: Symbol): Boolean =
      def isDefinedInEnclosing: Boolean = isEnclosing(sym.owner) || isEnclosing(sym.owner.companionClass)

      if (sym.flags.is(Flags.Private)) isDefinedInEnclosing
      else if (sym.flags.is(Flags.Protected)) {
        isDefinedInEnclosing || isEnclosing(owner) || sym.protectedWithin.exists(x => isEnclosing(x.typeSymbol))
      } else sym.privateWithin.forall(x => isEnclosing(x.typeSymbol))

    def hasParam(tpe: TypeRepr): Boolean = tpe match
      case _: ParamRef => true
      case x: TypeRef => hasParam(x.qualifier)
      case AppliedType(_, typeArgs) => typeArgs.exists(hasParam)
      case OrType(left, right) => hasParam(left) || hasParam(right)
      case AndType(left, right) => hasParam(left) || hasParam(right)
      case _ => false

    def isRequired(tpe: TypeRepr): Boolean =
      val foundTpe = tpe.baseType(codecSymbol)
      foundTpe =:= requiredTpe && haveSameNullability(requiredTpe, foundTpe)

    // Type arguments that weren't inferred can be any
    def replaceNotInferred(tpe: TypeRepr): TypeRepr = tpe match
      case AppliedType(tycon, typeArgs) => tycon.appliedTo(typeArgs.map { x =>
        if (isInferred(x)) replaceNotInferred(x)
        else TypeBounds.empty
      })
      case Refinement(parentTpe, name, TypeBounds(_, hi)) if !isInferred(hi) =>
        Refinement(replaceNotInferred(parentTpe), name, TypeBounds.empty)
      case _ => tpe

    def conformsToBounds(polyTpe: PolyType, typeArgs: ArrayBuffer[TypeRepr]): Boolean =
      val replacements = new ParamTypes(polyTpe, typeArgs) :: Nil
      val isAllInferred = typeArgs.forall(isInferred)
      typeArgs.indices.forall { i =>
        val typeArg = typeArgs(i)
        !isInferred(typeArg) || {
          val bounds = polyTpe.paramBounds(i)
          val upperTpe = replaceParams(bounds.hi, replacements)
          (!isInferred(upperTpe) || typeArg <:< replaceNotInferred(upperTpe)) &&
            (!isAllInferred || replaceParams(bounds.low, replacements) <:< typeArg)
        }
      }

    def isGenericUsable(sym: Symbol, polyTpe: PolyType, typeArgs: ArrayBuffer[TypeRepr]): Boolean =
      conformsToBounds(polyTpe, typeArgs) &&
        isUsable(sym, polyTpe.appliedTo(typeArgs.toList), polyTpe.resType, Nil) { (paramTpe, argTpe) =>
          val newTypeArgs = typeArgs.clone()
          inferTypeArgsFromArg(paramTpe, argTpe, newTypeArgs)
          var isChanged = false
          typeArgs.indices.foreach { i =>
            if (isInferred(typeArgs(i))) newTypeArgs(i) = typeArgs(i)
            else if (isInferred(newTypeArgs(i))) isChanged = true
          }
          if (isChanged) new Some(isGenericUsable(sym, polyTpe, newTypeArgs))
          else None
        }

    def hasDefault(sym: Symbol, paramName: String): Boolean =
      sym.paramSymss.exists(_.exists(x => x.name == paramName && x.flags.is(Flags.HasDefault)))

    // `retry` returns a result for the generic implicit when its type arguments were inferred from the type of the found argument
    def isUsable(sym: Symbol, tpe: TypeRepr, declaredTpe: TypeRepr, replacements: List[ParamTypes])
                (retry: (TypeRepr, TypeRepr) => Option[Boolean]): Boolean = (tpe, declaredTpe) match
      case (methodTpe: MethodType, _) if !methodTpe.isImplicit => false // implicit conversions
      case (methodTpe @ MethodType(names, paramTypes, resTpe), MethodType(_, declaredParamTypes, declaredResTpe)) =>
        val argTypes = new ArrayBuffer[TypeRepr]
        val newReplacements = new ParamTypes(methodTpe, argTypes) :: replacements
        var result: Option[Boolean] = None
        paramTypes.corresponds(declaredParamTypes) { (x, declaredParamTpe) =>
          val paramTpe = replaceParams(resultType(x), newReplacements).dealias
          val searchTpe = replaceNotInferred(paramTpe)
          Implicits.search(searchTpe) match
            case s: ImplicitSearchSuccess =>
              val argTpe = argType(s.tree)
              argTypes.addOne(argTpe)
              result = retry(resultType(declaredParamTpe), argTpe)
              if (result.isEmpty && searchTpe == paramTpe && checkNullability(s.tree, paramTpe).isLeft) result = new Some(false)
            case _: AmbiguousImplicits => result = new Some(true)
            case _ =>
              if (hasDefault(sym, names(argTypes.size))) argTypes.addOne(paramTpe)
              else result = new Some(false)
          result.isEmpty
        }
        result.getOrElse(isUsable(sym, resTpe, declaredResTpe, newReplacements)(retry))
      case _ => isRequired(replaceParams(resultType(tpe), replacements))

    (owner.fieldMembers ::: owner.methodMembers).filter { sym =>
      isImplicit(sym) && !isEnclosing(sym) && isAccessible(sym) && {
        val tpe = ownerTpe.memberType(sym).widen
        val typeArgs = tpe match
          case polyTpe: PolyType => inferTypeArgsFromResult(polyTpe, requiredTpe, true, false)
          case _ => null
        val declaredTpe = tpe match
          case polyTpe: PolyType => polyTpe.appliedTo(typeArgs.toList)
          case _ => tpe
        val declaredResultTpe = resultType(declaredTpe)
        declaredResultTpe.derivesFrom(codecSymbol) && !(ignoreForAny && isForAny(tpe)) &&
          (codecValueType(declaredResultTpe).exists(hasParam) || isRequired(declaredResultTpe)) && (tpe match
            case polyTpe: PolyType => isGenericUsable(sym, polyTpe, typeArgs)
            case _ => isUsable(sym, tpe, tpe, Nil)((_, _) => None))
      }
    }

  // Returns references to objects from the implicit scope of the type: companions of its classes, their parents, and their type
  // arguments, and objects where they are defined
  private def implicitScope(tpe: TypeRepr): List[Term] =
    val classes = new mutable.HashSet[Symbol]
    val refs = new mutable.LinkedHashMap[Symbol, Term]

    @tailrec
    def addPrefix(tpe: Option[TypeRepr]): Unit = tpe match
      case Some(x: TermRef) if !x.termSymbol.flags.is(Flags.Package) =>
        refs.getOrElseUpdate(x.termSymbol, Ident(x))
        addPrefix(prefix(x))
      case _ =>

    def addDefinition(tpe: TypeRepr, sym: Symbol): Unit =
      val pre = prefix(tpe)
      val module = sym.companionModule
      if (!module.isNoSymbol) refs.getOrElseUpdate(module, selectFrom(pre, module))
      addPrefix(pre)

    def add(tpe: TypeRepr): Unit = tpe.dealias match
      case OrType(left, right) =>
        add(left)
        add(right)
      case AndType(left, right) =>
        add(left)
        add(right)
      case TypeBounds(_, upperTpe) => add(upperTpe)
      case Refinement(parentTpe, _, _) => add(parentTpe)
      case x: TermRef => add(x.widen)
      case x @ (_: TypeRef | _: AppliedType) =>
        // Parents of each class are checked once because their type arguments can grow endlessly
        if (x.typeSymbol.isClassDef && classes.add(x.typeSymbol)) x.baseClasses.foreach { cls =>
          val baseTpe = x.baseType(cls)
          addDefinition(baseTpe, cls)
          typeArgs(baseTpe).foreach(add)
        } else {
          addDefinition(x, x.typeSymbol)
          typeArgs(x).foreach(add)
        }
      case _ =>

    add(tpe)
    refs.values.toList

  // Returns the codec from the implicit scope that is preferred by the compiler, or the first one of ambiguous codecs
  private def findCodecInImplicitScope(tpe: TypeRepr, codecTpe: TypeRepr, ignoreForAny: Boolean): Option[(Term, Symbol, Boolean)] =
    def isPreferred(x: Symbol, y: Symbol): Boolean =
      x == y || x.owner.typeRef.derivesFrom(y.owner) || {
        val xCompanion = x.owner.companionClass
        val yCompanion = y.owner.companionClass
        !xCompanion.isNoSymbol && !yCompanion.isNoSymbol && xCompanion.typeRef.derivesFrom(yCompanion)
      }

    val codecs = implicitScope(tpe).flatMap(ref => findImplicitMembers(ref.tpe.widen, codecTpe, ignoreForAny).map((ref, _)))
    codecs.find((_, x) => codecs.forall((_, y) => isPreferred(x, y))) match
      case Some((ref, sym)) => new Some((ref, sym, false))
      case _ => codecs.headOption.map((ref, sym) => (ref, sym, true))

  // Before Scala 3.7 the search cannot skip codecs with other nullability. Codecs hidden by them are used only from the implicit
  // scope of the required type, if there are no other candidates, otherwise it is an error
  private def findHiddenCodec(tpe: TypeRepr, codecTpe: TypeRepr, mismatch: NullabilityMismatch,
                              ignoreForAny: Boolean): Option[Expr[JsonValueCodec[?]]] =
    val foundName = implicitSymbol(mismatch.tree).name

    var owner = Symbol.spliceOwner
    while (!owner.isNoSymbol) {
      if (owner.isClassDef && !owner.flags.is(Flags.Package)) {
        // Codecs with the same name are shadowed, so the compiler never uses them
        findImplicitMembers(This(owner).tpe, codecTpe, ignoreForAny).find(_.name != foundName)
          .foreach(hiddenError(tpe, _, foundName))
      }
      owner = owner.owner
    }
    findCodecInImplicitScope(tpe, codecTpe, ignoreForAny).map { (ref, sym, isAmbiguous) =>
      if (isAmbiguous) hiddenError(tpe, sym, foundName)
      selectHiddenCodec(tpe, ref, sym, foundName)
    }

  private def hiddenError(tpe: TypeRepr, sym: Symbol, foundName: String): Nothing =
    cannotUseImplicitError(tpe, s"'${sym.name}' is hidden by '$foundName', please keep only one of them implicit" +
      (if (searchIgnoringMethod.isDefined) "" else " or use Scala 3.7 or later"))

  private def selectHiddenCodec(tpe: TypeRepr, ref: Term, sym: Symbol, foundName: String): Expr[JsonValueCodec[?]] =
    ref.tpe.memberType(sym).widen match
      case _: LambdaType => hiddenError(tpe, sym, foundName) // has type or context parameters
      case _ => ref.select(sym).asExpr.asInstanceOf[Expr[JsonValueCodec[?]]]

  private def cannotUseImplicitError(tpe: TypeRepr, cause: String): Nothing =
    cannotUseImplicitError(TypeRepr.of[JsonValueCodec[?]], tpe, cause)

  private def nullabilityError(tpe: TypeRepr, x: NullabilityMismatch): Nothing =
    if (x.foundTpe.derivesFrom(mirrorSymbol)) {
      cannotUseImplicitError(tpe, "it requires an instance of `Mirror` for the type with `Null` that never exists")
    } else {
      fail(s"No implicit '${TypeRepr.of[JsonValueCodec[?]].show}' defined for '${tpe.show}'. Please provide an implicitly " +
        "accessible codec for it.")
    }

  // Implicit codecs of ADT leaf classes cannot write discriminator fields, so they are ignored when derivation of nested
  // classes is turned off
  private def findImplicitValueCodec(tpe: TypeRepr, isAdtLeaf: Boolean = false): Option[Expr[JsonValueCodec[?]]] =
    if (isAdtLeaf && !cfg.deriveNestedClasses && cfg.discriminatorFieldName.isDefined) None
    else inferredValueCodecs.getOrElseUpdate(tpe, {
      val codecTpe = jsonValueCodecTpe.appliedTo(tpe)

      // The codec that is being defined, or a codec for the `T | Null` type of the root value
      def isRootCodec(x: NullabilityMismatch): Boolean =
        nonNullRootTpe.contains(tpe) || isEnclosingCodec(implicitSymbol(x.tree), typeArg1(x.foundTpe))

      // Codecs for `T` can be used for `T | Null`, because the derived code handles `null` values
      def isUsedForNonNull(x: NullabilityMismatch): Boolean = isNullable(tpe) && !isNullable(typeArg1(x.foundTpe))

      // Codecs can be derived when the found one doesn't handle all `null` values, but not when it does that for more types, like
      // a codec for `List[T | Null]` for `List[T]`
      def canDerive(x: NullabilityMismatch): Boolean = isRootCodec(x) || isUsedForNonNull(x) || !hasTypeArgs(x.tree) && {
        val foundTpe = typeArg1(x.foundTpe)
        (isNullable(tpe) || !isNullable(foundTpe)) && !isNullAllowed(tpe, foundTpe)
      }

      // The codec for `T` is preferred for `T | Null` over codecs for any type
      def isForNonNull(x: NullabilityMismatch): Boolean =
        nonNullType(tpe).exists(y => haveSameNullability(y, typeArg1(x.foundTpe)))

      // Codecs that are generated for `T` and `T | Null` by the same `make` call differ only in handling of `null` values
      def isMakeForNonNull(tree: Term, call: Term): Boolean =
        isMakeCall(tree) && nonNullType(tpe).exists(x => codecValueType(call.tpe.widen).exists(haveSameNullability(x, _)))

      var skippedCodec: Option[NullabilityMismatch] = None

      @tailrec
      def search(ignored: List[Symbol], isNonNullFound: Boolean, cause: Option[NullabilityMismatch]): Option[Expr[JsonValueCodec[?]]] =
        searchIgnoring(codecTpe, ignored) match
          case s: ImplicitSearchSuccess =>
            val call = implicitCall(s.tree)
            checkNullability(s.tree, codecTpe) match
              case Left(x) =>
                if (x.tree ne call) nullabilityError(tpe, x)
                val sym = implicitSymbol(call)
                val newCause = if (cause.isDefined || canDerive(x)) cause else new Some(x)
                if (skippedCodec.isEmpty && newCause.isEmpty && !isRootCodec(x) && !isUsedForNonNull(x)) skippedCodec = new Some(x)
                val newIsNonNullFound = isNonNullFound || isForNonNull(x)
                if (searchIgnoringMethod.isDefined && !ignored.contains(sym)) search(sym :: ignored, newIsNonNullFound, newCause)
                else {
                  val hiddenCodec = findHiddenCodec(tpe, codecTpe, x, newIsNonNullFound)
                  if (hiddenCodec.isEmpty) newCause.foreach(nullabilityError(tpe, _))
                  hiddenCodec
                }
              case Right(tree) =>
                // Without explicit nulls a codec for `T` can be defined by the `make` call for `T | Null`
                if (nonNullRootTpe.exists(_ =:= tpe) && isEnclosingCodec(implicitSymbol(call), tpe)) None
                else if (isNonNullFound && isImplicitForAny(call)) {
                  cause.foreach(nullabilityError(tpe, _))
                  None
                } else if ((tree ne s.tree) && isMakeForNonNull(s.tree, call)) {
                  // The codec that is already expanded for `T` is used for `T | Null`, because expanding of nested codecs again
                  // increases compilation time and size of generated code exponentially
                  if (ignored eq Nil) {
                    nonNullType(tpe).foreach { nonNullTpe =>
                      inferredValueCodecs.getOrElseUpdate(nonNullTpe, new Some(s.tree.asExpr.asInstanceOf[Expr[JsonValueCodec[?]]]))
                    }
                  }
                  None
                } else new Some(tree.asExpr.asInstanceOf[Expr[JsonValueCodec[?]]])
          // Codecs for `T` can be ambiguous when the preferred one is skipped
          case _: AmbiguousImplicits if isNonNullFound =>
            cause.foreach(nullabilityError(tpe, _))
            None
          case f: AmbiguousImplicits => cannotUseImplicitError(tpe, f.explanation)
          case f: ImplicitSearchFailure =>
            // Codecs are skipped by their symbols, that are the same for all objects that inherit them
            val codec =
              if (ignored.forall(x => !x.owner.isClassDef || x.owner.flags.is(Flags.Module))) None
              else {
                findCodecInImplicitScope(tpe, codecTpe, isNonNullFound).collect { case (ref, sym, false) if ignored.contains(sym) =>
                  selectHiddenCodec(tpe, ref, sym, sym.name)
                }
              }
            if (codec.isEmpty) {
              cause.foreach(nullabilityError(tpe, _))
              f match
                case _: NoMatchingImplicits =>
                case _ => valueCodecSearchFailures.update(tpe, f.explanation)
            }
            codec

      val codec =
        if (isRootType(tpe)) None
        else search(Nil, false, None)
      if (codec.isEmpty) skippedCodec.foreach { x =>
        warn(s"The found '${implicitSymbol(x.tree).name}' is '${x.foundTpe.show}', so it isn't used for '${tpe.show}', and a new " +
          "codec is derived. Please define an implicit value for this type if they should have the same JSON representation.")
      }
      codec
    })

  private def withMathContextFor(precision: Int): Expr[MathContext] =
    if (precision == MathContext.DECIMAL128.getPrecision) '{ (MathContext.DECIMAL128: java.math.MathContext) }
    else if (precision == MathContext.DECIMAL64.getPrecision) '{ (MathContext.DECIMAL64: java.math.MathContext) }
    else if (precision == MathContext.DECIMAL32.getPrecision) '{ (MathContext.DECIMAL32: java.math.MathContext) }
    else if (precision == MathContext.UNLIMITED.getPrecision) '{ (MathContext.UNLIMITED: java.math.MathContext) }
    else {
      refs.getOrElseUpdate(new MathContextValueKey(precision), addField(s"mc${refs.size}", TypeRepr.of[MathContext],
        '{ new MathContext(${Expr(precision)}, java.math.RoundingMode.HALF_EVEN) }.asTerm)).asExpr.asInstanceOf[Expr[MathContext]]
    }

  // Defines a value outside the codec, and returns a reference to it. The compiler passes such values as parameters of the
  // codec constructor, but JVMs limit the number of parameters by 254, so only the first of them are separate values, and
  // the rest are elements of the array, that leaves room for other values from the scope of the macro call
  private def addField(name: String, tpe: TypeRepr, value: Term): Term =
    if (fieldSyms.size < 200) {
      val sym = symbol(name, tpe)
      fieldSyms.addOne(sym)
      defs.addOne(ValDef(sym, new Some(value)))
      Ref(sym)
    } else {
      fieldSyms.addOne(extraFieldsSym)
      extraFields.addOne(value)
      tpe.asType match { case '[t] => '{ $extraFieldsRef(${Expr(extraFields.size - 1)}).asInstanceOf[t] }.asTerm }
    }

  private def extraFieldsRef: Expr[Array[AnyRef]] =
    '{ ${Ref(extraFieldsSym).asExpr.asInstanceOf[Expr[IArray[AnyRef]]]}.asInstanceOf[Array[AnyRef]] }

  private def genDuplicatedKeyError(in: Expr[JsonReader], name: String)(using Quotes): Expr[Nothing] =
    '{ $in.duplicatedKeyError(${Expr(name)}) }

  // Returns an array of field names for the decoded class. The array is initialized in a separate method to keep the
  // size of the bytecode for codec initialization proportional to the number of classes, not fields.
  // The array is stored as an immutable one to allow capturing by codecs which pass separation checking of Scala 3,
  // and it is cast back to a mutable array for reading without calls of extension methods of `IArray`
  private def withFieldNamesFor(names: List[String])(using Quotes): Term = {
    val n = fieldNamesNum
    fieldNamesNum += 1
    val initSym = Symbol.newMethod(Symbol.spliceOwner, s"nsi$n", MethodType(Nil)(_ => Nil, _ => TypeRepr.of[IArray[String]]))
    defs.addOne(DefDef(initSym, _ => new Some('{
      Array[String](${Varargs(names.map(Expr(_)))}*).asInstanceOf[IArray[String]]
    }.asTerm.changeOwner(initSym))))
    val ns = addField(s"ns$n", TypeRepr.of[IArray[String]], Apply(Ref(initSym), Nil)).asExpr.asInstanceOf[Expr[IArray[String]]]
    '{ $ns.asInstanceOf[Array[String]] }.asTerm
  }

  private def genFieldName(ns: Expr[Array[String]], offset: Int, i: Expr[Int])(using Quotes): Expr[String] =
    if (offset == 0) '{ $ns($i) }
    else '{ $ns($i + ${Expr(offset)}) }

  // Adds a method to the codec. Methods that don't use fields of the codec refer to it explicitly, otherwise the compiler moves
  // them to an enclosing object of the codec as static ones, and calls of them from other threads are blocked until the
  // object is initialized
  private def addLocalMethod(sym: Symbol)(f: List[Term] => Term): Unit =
    localDefs.addOne(DefDef(sym, params => {
      val body = f(params.head.asInstanceOf[List[Term]]).changeOwner(sym)
      new Some(if (usesCodecFields(body)) body
      else {
        val codec = genCodec.asTerm
        Block(ValDef(Symbol.newVal(sym, freshName("c"), codec.tpe.widen, Flags.EmptyFlags, Symbol.noSymbol), new Some(codec)) :: Nil, body)
      })
    }))

  private def genCodec: Expr[Any] =
    var classSym = localDefsOwner
    while (!classSym.isClassDef) classSym = classSym.owner
    This(classSym).asExpr

  // Values that are defined outside the codec are stored in its fields when they are used by its methods
  private def usesCodecFields(body: Term): Boolean =
    new TreeAccumulator[Boolean] {
      def foldTree(x: Boolean, tree: Tree)(owner: Symbol): Boolean = x || (tree match
        case ident: Ident if fieldSyms(ident.symbol) => true
        case _ => foldOverTree(x, tree)(owner))
    }.foldTree(false, body)(Symbol.spliceOwner)

  // Places generated methods as local definitions of the codec method whose body is generated by `f`. Methods are
  // created with the codec method as the owner, so only the body needs to change its owner
  private def withLocalDefs[T: Type](f: => Expr[T])(using q: Quotes): Expr[T] = {
    val owner = q.reflect.Symbol.spliceOwner.asInstanceOf[Symbol]
    localDefsOwner = owner
    localDefs = new mutable.ListBuffer[Definition]
    val body = f.asTerm.changeOwner(owner)
    if (localDefs.isEmpty) body.asExpr.asInstanceOf[Expr[T]]
    else Block(localDefs.toList, body).asExpr.asInstanceOf[Expr[T]]
  }

  private def genNewArray[T: Type](size: Expr[Int]): Expr[Array[T]] =
    val tpe = TypeRepr.of[T].dealias
    val sTpe = opaqueDealias(tpe)
    if (isOpt(sTpe) && isOpaqueReferenceOrSubtype(opaqueDealias(typeArg1(sTpe)))) { // the compiler crashes on creation of them
      fail(s"Arrays of '${tpe.show}' aren't supported. Please consider using other collections, like 'List' or 'Vector'.")
    }
    Apply(TypeApply(newArray, List(TypeTree.of[T])), List(size.asTerm)).asExpr.asInstanceOf[Expr[Array[T]]]

  private def getScalaEnumInfo(tpe: TypeRepr): ScalaEnumInfo = typeInfos.getOrElseUpdate(tpe, {
    tpe match
      case TypeRef(eTpe, _) =>
        val eSym = eTpe.termSymbol
        val nonStableValues = new ArrayBuffer[String]
        val stableValues = eSym.moduleClass.declaredFields.flatMap { f =>
          if (eTpe.memberType(f) <:< tpe) {
            val flags = f.flags
            val reason =
              if (flags.is(Flags.Lazy)) "lazy"
              else if (flags.is(Flags.Mutable)) "mutable"
              else if (flags.is(Flags.Private) || flags.is(Flags.Protected) || f.privateWithin.isDefined) "not public"
              else ""
            if (reason.isEmpty) (Select(Ref(eSym), f), f.name) :: Nil
            else {
              nonStableValues.addOne(s"'${f.name}' ($reason)")
              Nil
            }
          } else Nil
        }
        if (nonStableValues.nonEmpty) {
          val (parsed, parsing) =
            if (cfg.useScalaEnumValueId) ("parsed", "parsing")
            else ("parsed and serialized", "parsing and serialization")
          warn(s"Values ${nonStableValues.mkString(", ")} of Scala enumeration '${eSym.fullName}' will be $parsed " +
            s"using a slower lookup. Please consider defining them as public non-lazy 'val's for the fastest $parsing.")
        }
        new ScalaEnumInfo(stableValues)
  }).asInstanceOf[ScalaEnumInfo]

  // Generates writing of a name of the Scala enumeration value (`x`) like for enum ADTs: using `@switch` by indexes
  // of stable values with constant names that are written by `writeConstName`. Indexes of stable values (plus 1, to
  // have `0` for unknown values in case of racy reads of the array) are stored in an array that is indexed by ids of
  // values and initialized lazily once all stable values are initialized.
  // Values that are not stable ones or which actual names are not equal to names of their `val`s are written by
  // `writeName` with their actual names.
  private def genWriteScala2EnumerationName(tpe: TypeRepr, x: Expr[Enumeration#Value],
                                            writeConstName: String => Expr[Unit],
                                            writeName: Expr[String] => Expr[Unit])(using Quotes): Expr[Unit] =
    val stableValues = getScalaEnumInfo(tpe).stableValues
    val writeActualName = writeName('{ $x.toString })
    if (stableValues.isEmpty) writeActualName
    else {
      val index = Apply(refs.getOrElse(new ScalaEnumNameKey(tpe), {
        val n = refs.size
        val sym = Symbol.newMethod(localDefsOwner, s"en$n", MethodType("x" :: Nil)(_ => tpe :: Nil, _ => intTpe))
        val ref = Ref(sym)
        refs.update(new ScalaEnumNameKey(tpe), ref)
        val indexes = addField(s"ens$n", TypeRepr.of[IArray[IArray[Int]]],
          '{ new Array[IArray[Int]](1).asInstanceOf[IArray[IArray[Int]]] }.asTerm).asExpr.asInstanceOf[Expr[IArray[IArray[Int]]]]
        val indexesInitSym = Symbol.newMethod(localDefsOwner, s"eni$n", MethodType(Nil)(_ => Nil, _ => TypeRepr.of[Array[Int]]))
        val stableValueRefs = Varargs(stableValues.map(_._1.asExpr.asInstanceOf[Expr[AnyRef]]))
        val stableNames = Varargs(stableValues.map(v => Expr(v._2)))
        addLocalMethod(indexesInitSym)(_ => withMutableArray[Int, Array[Int]] { (is, setIs) =>
          '{
            val vs = Array[AnyRef]($stableValueRefs*)
            val ns = Array[String]($stableNames*)
            var i = 0
            while (i < vs.length && (vs(i) != null)) i += 1
            if (i == vs.length) {
              var maxId = -1
              i = 0
              while (i < vs.length) {
                val id = vs(i).asInstanceOf[Enumeration#Value].id
                if (id > maxId) maxId = id
                i += 1
              }
              if (maxId > (vs.length << 2) + 64) maxId = -1
              ${setIs('{ new Array[Int](maxId + 1) })}
              i = 0
              while (i < vs.length) {
                val v = vs(i)
                val id = v.asInstanceOf[Enumeration#Value].id
                if (id >= 0 && id <= maxId && v.toString == ns(i)) $is(id) = i + 1
                i += 1
              }
              ${genSetHolder(indexes, '{ $is.asInstanceOf[IArray[Int]] })}
              $is
            } else null.asInstanceOf[Array[Int]]
          }
        }.asTerm)
        val indexesInit = Apply(Ref(indexesInitSym), Nil).asExpr.asInstanceOf[Expr[Array[Int]]]
        addLocalMethod(sym) { params =>
          val x = params.head.asExpr.asInstanceOf[Expr[Enumeration#Value]]
          '{
            val is = {
              val is0 = $indexes.asInstanceOf[Array[Array[Int]]](0)
              if (is0 != null) is0
              else $indexesInit
            }
            val i = $x.id
            if ((is != null) && i >= 0 && i < is.length) is(i)
            else 0
          }.asTerm
        }
        ref
      }), x.asTerm :: Nil)
      val cases = stableValues.map {
        var i = 0
        v =>
          i += 1
          CaseDef(Literal(IntConstant(i)), None, writeConstName(v._2).asTerm)
      } :+ CaseDef(Wildcard(), None, writeActualName.asTerm)
      Match(index, cases).asExpr.asInstanceOf[Expr[Unit]]
    }

  // Generates writing of a name of the Java enum value (`x`) like for enum ADTs: with constant names that are written
  // by `writeConstName`. Small enums are matched by references to values, others are matched using `@switch` by
  // indexes of values. Indexes of values (plus 1, to have `0` for unknown values in case of racy reads of the array)
  // are stored in an array that is indexed by ordinals of values and initialized lazily once all values are
  // initialized.
  // Unknown values are written by `writeName`.
  private def genWriteJavaEnumName(tpe: TypeRepr, x: Expr[java.lang.Enum[?]], writeConstName: String => Expr[Unit],
                                   writeName: Expr[Unit])(using Quotes): Expr[Unit] =
    val valueInfos = getJavaEnumInfo(tpe).valueInfos
    if (valueInfos.isEmpty) writeName
    else if (valueInfos.size <= 8) valueInfos.foldRight(writeName) { (v, acc) =>
      val ref = Ref(v.value).asExpr.asInstanceOf[Expr[java.lang.Enum[?]]]
      '{ if ($x eq $ref) ${writeConstName(v.name)} else $acc }
    } else {
      val index = Apply(refs.getOrElse(new JavaEnumNameKey(tpe), {
        val n = refs.size
        val sym = Symbol.newMethod(localDefsOwner, s"jn$n", MethodType("x" :: Nil)(_ => tpe :: Nil, _ => intTpe))
        val ref = Ref(sym)
        refs.update(new JavaEnumNameKey(tpe), ref)
        val indexes = addField(s"jns$n", TypeRepr.of[IArray[IArray[Int]]],
          '{ new Array[IArray[Int]](1).asInstanceOf[IArray[IArray[Int]]] }.asTerm).asExpr.asInstanceOf[Expr[IArray[IArray[Int]]]]
        val indexesInitSym = Symbol.newMethod(localDefsOwner, s"jni$n", MethodType(Nil)(_ => Nil, _ => TypeRepr.of[Array[Int]]))
        val valueRefs = Varargs(valueInfos.map(v => Ref(v.value).asExpr.asInstanceOf[Expr[java.lang.Enum[?]]]))
        addLocalMethod(indexesInitSym)(_ => withMutableArray[Int, Array[Int]] { (is, setIs) =>
          '{
            val vs = Array[java.lang.Enum[?]]($valueRefs*)
            var i = 0
            while (i < vs.length && (vs(i) != null)) i += 1
            if (i == vs.length) {
              var maxOrdinal = -1
              i = 0
              while (i < vs.length) {
                val o = vs(i).ordinal
                if (o > maxOrdinal) maxOrdinal = o
                i += 1
              }
              ${setIs('{ new Array[Int](maxOrdinal + 1) })}
              i = 0
              while (i < vs.length) {
                $is(vs(i).ordinal) = i + 1
                i += 1
              }
              ${genSetHolder(indexes, '{ $is.asInstanceOf[IArray[Int]] })}
              $is
            } else null.asInstanceOf[Array[Int]]
          }
        }.asTerm)
        val indexesInit = Apply(Ref(indexesInitSym), Nil).asExpr.asInstanceOf[Expr[Array[Int]]]
        addLocalMethod(sym) { params =>
          val x = params.head.asExpr.asInstanceOf[Expr[java.lang.Enum[?]]]
          '{
            val is = {
              val is0 = $indexes.asInstanceOf[Array[Array[Int]]](0)
              if (is0 != null) is0
              else $indexesInit
            }
            val i = $x.ordinal
            if ((is != null) && i < is.length) is(i)
            else 0
          }.asTerm
        }
        ref
      }), x.asTerm :: Nil)
      val cases = valueInfos.map {
        var i = 0
        v =>
          i += 1
          CaseDef(Literal(IntConstant(i)), None, writeConstName(v.name).asTerm)
      } :+ CaseDef(Wildcard(), None, writeName.asTerm)
      Match(index, cases).asExpr.asInstanceOf[Expr[Unit]]
    }

  // Generates a call of the method that looks up a value of the Scala enumeration by id (`(i: Int)`) or by name
  // from the internal char buffer (`(in: JsonReader, l: Int)`) and returns `null` if the value is not found.
  // Values that are defined as public `val`s of the enumeration object (stable values) are matched like enum
  // ADTs: by names using `@switch` by hashes of `val` names for stable values which actual names are checked
  // once to be equal to their `val` names, or by ids using an array that is indexed by ids of stable values.
  // Other values (including ones that are added after the codec creation) are looked up with a slow path and
  // cached in `ConcurrentHashMap`.
  private def genScala2EnumerationLookup[E <: Enumeration#Value: Type](tpe: TypeRepr, args: List[Term])(using Quotes): Expr[E] =
    val refKey = new ScalaEnumValueKey(tpe)
    Apply(refs.getOrElse(refKey, {
      val n = refs.size
      val e = scala2EnumerationObject(tpe)
      val stableValues = getScalaEnumInfo(tpe).stableValues.map(v => (v._1.asExpr.asInstanceOf[Expr[E]], v._2))
      val stableValueRefs = Varargs(stableValues.map(_._1))
      val methodTpe =
        if (cfg.useScalaEnumValueId) MethodType("i" :: Nil)(_ => intTpe :: Nil, _ => tpe)
        else MethodType("in" :: "l" :: Nil)(_ => jsonReaderTpe :: intTpe :: Nil, _ => tpe)
      val slowSym = Symbol.newMethod(localDefsOwner, s"es$n", methodTpe)
      val sym = Symbol.newMethod(localDefsOwner, s"el$n", methodTpe)
      val ref = Ref(sym)
      refs.update(refKey, ref)
      if (cfg.useScalaEnumValueId) {
        val cache = addField(s"ec$n", TypeRepr.of[ConcurrentHashMap[Int, E]],
          '{ new ConcurrentHashMap[Int, E] }.asTerm).asExpr.asInstanceOf[Expr[ConcurrentHashMap[Int, E]]]
        addLocalMethod(slowSym) { params =>
          val i = params.head.asExpr.asInstanceOf[Expr[Int]]
          '{
            var x = $cache.get($i)
            if (x == null) {
              val it = $e.values.iterator
              while ((x == null) && it.hasNext) {
                val v = it.next()
                if (v.id == $i) x = v.asInstanceOf[E]
              }
              if (x != null) $cache.put($i, x)
            }
            x
          }.asTerm
        }
        if (stableValues.isEmpty) {
          addLocalMethod(sym)(params => Apply(Ref(slowSym), params))
        } else {
          val stable = addField(s"ev$n", TypeRepr.of[AtomicReference[IArray[AnyRef]]],
            '{ new AtomicReference[IArray[AnyRef]](null.asInstanceOf[IArray[AnyRef]]) }.asTerm)
            .asExpr.asInstanceOf[Expr[AtomicReference[IArray[AnyRef]]]]
          val stableInitSym = Symbol.newMethod(localDefsOwner, s"ei$n", MethodType(Nil)(_ => Nil, _ => TypeRepr.of[Array[AnyRef]]))
          addLocalMethod(stableInitSym)(_ => withMutableArray[AnyRef, Array[AnyRef]] { (es, setEs) =>
            '{
              val vs = Array[AnyRef]($stableValueRefs*)
              var i = 0
              while (i < vs.length && (vs(i) != null)) i += 1
              if (i == vs.length) {
                var maxId = -1
                i = 0
                while (i < vs.length) {
                  val id = vs(i).asInstanceOf[E].id
                  if (id > maxId) maxId = id
                  i += 1
                }
                if (maxId > (vs.length << 2) + 64) maxId = -1
                ${setEs('{ new Array[AnyRef](maxId + 1) })}
                i = 0
                while (i < vs.length) {
                  val id = vs(i).asInstanceOf[E].id
                  if (id >= 0 && id <= maxId) $es(id) = vs(i)
                  i += 1
                }
                $stable.set($es.asInstanceOf[IArray[AnyRef]])
                $es
              } else null.asInstanceOf[Array[AnyRef]]
            }
          }.asTerm)
          val stableInit = Apply(Ref(stableInitSym), Nil).asExpr.asInstanceOf[Expr[Array[AnyRef]]]
          addLocalMethod(sym) { params =>
            val i = params.head.asExpr.asInstanceOf[Expr[Int]]
            val slow = Apply(Ref(slowSym), i.asTerm :: Nil).asExpr.asInstanceOf[Expr[E]]
            '{
              val vs = {
                val vs0 = $stable.get.asInstanceOf[Array[AnyRef]]
                if (vs0 != null) vs0
                else $stableInit
              }
              var x: E = null.asInstanceOf[E]
              if ((vs != null) && $i >= 0 && $i < vs.length) x = vs($i).asInstanceOf[E]
              if (x == null) x = $slow
              x
            }.asTerm
          }
        }
      } else {
        val cache = addField(s"ec$n", TypeRepr.of[ConcurrentHashMap[Int, IArray[AnyRef]]],
          '{ new ConcurrentHashMap[Int, IArray[AnyRef]] }.asTerm).asExpr.asInstanceOf[Expr[ConcurrentHashMap[Int, IArray[AnyRef]]]]
        addLocalMethod(slowSym) { params =>
          val List(inParam, lParam) = params
          val in = inParam.asExpr.asInstanceOf[Expr[JsonReader]]
          val l = lParam.asExpr.asInstanceOf[Expr[Int]]
          '{
            val h = $in.charBufToHashCode($l)
            var x: E = null.asInstanceOf[E]
            val b = $cache.get(h).asInstanceOf[Array[AnyRef]]
            if (b != null) {
              var j = 0
              while (j < b.length) {
                if ($in.isCharBufEqualsTo($l, b(j).asInstanceOf[String])) {
                  x = b(j + 1).asInstanceOf[E]
                  j = b.length
                } else j += 2
              }
            }
            if (x == null) {
              val it = $e.values.iterator
              var s: String = null.asInstanceOf[String]
              while ((x == null) && it.hasNext) {
                val v = it.next()
                s = v.toString
                if ($in.isCharBufEqualsTo($l, s)) x = v.asInstanceOf[E]
              }
              if (x != null) {
                $cache.merge(h, Array[AnyRef](s, x).asInstanceOf[IArray[AnyRef]],
                  new java.util.function.BiFunction[IArray[AnyRef], IArray[AnyRef], IArray[AnyRef]] {
                    def apply(oib: IArray[AnyRef], nib: IArray[AnyRef]): IArray[AnyRef] = {
                      val ob = oib.asInstanceOf[Array[AnyRef]]
                      val nb = nib.asInstanceOf[Array[AnyRef]]
                      var j = 0
                      while (j < ob.length && ob(j) != nb(0)) j += 2
                      if (j < ob.length) oib
                      else {
                        val b = new Array[AnyRef](ob.length + 2)
                        System.arraycopy(ob, 0, b, 0, ob.length)
                        System.arraycopy(nb, 0, b, ob.length, 2)
                        b.asInstanceOf[IArray[AnyRef]]
                      }
                    }
                  })
              }
            }
            x
          }.asTerm
        }
        if (stableValues.isEmpty) {
          addLocalMethod(sym)(params => Apply(Ref(slowSym), params))
        } else {
          val stable = addField(s"ev$n", TypeRepr.of[IArray[IArray[Boolean]]],
            '{ new Array[IArray[Boolean]](1).asInstanceOf[IArray[IArray[Boolean]]] }.asTerm)
            .asExpr.asInstanceOf[Expr[IArray[IArray[Boolean]]]]
          val stableInitSym = Symbol.newMethod(localDefsOwner, s"ei$n", MethodType(Nil)(_ => Nil, _ => TypeRepr.of[Array[Boolean]]))
          val stableNames = Varargs(stableValues.map(v => Expr(v._2)))
          addLocalMethod(stableInitSym)(_ => withMutableArray[Boolean, Array[Boolean]] { (fs, setFs) =>
            '{
              val vs = Array[AnyRef]($stableValueRefs*)
              val ns = Array[String]($stableNames*)
              var i = 0
              while (i < vs.length && (vs(i) != null)) i += 1
              if (i == vs.length) {
                ${setFs('{ new Array[Boolean](vs.length) })}
                i = 0
                while (i < vs.length) {
                  $fs(i) = vs(i).toString == ns(i)
                  i += 1
                }
                ${genSetHolder(stable, '{ $fs.asInstanceOf[IArray[Boolean]] })}
                $fs
              } else null.asInstanceOf[Array[Boolean]]
            }
          }.asTerm)
          val stableInit = Apply(Ref(stableInitSym), Nil).asExpr.asInstanceOf[Expr[Array[Boolean]]]
          addLocalMethod(sym) { params =>
            val List(inParam, lParam) = params
            val in = inParam.asExpr.asInstanceOf[Expr[JsonReader]]
            val l = lParam.asExpr.asInstanceOf[Expr[Int]]
            val slow = Apply(Ref(slowSym), in.asTerm :: l.asTerm :: Nil).asExpr.asInstanceOf[Expr[E]]

            val stableValueInfos = stableValues.zipWithIndex

            def genReadStable(fs: Expr[Array[Boolean]])(using Quotes): Expr[E] = {
              def genReadCollisions(vs: collection.Seq[((Expr[E], String), Int)]): Expr[E] =
                vs.foldRight(slow) { case (((v, n), k), acc) =>
                  '{
                    if ($in.isCharBufEqualsTo($l, ${Expr(n)}) && $fs(${Expr(k)})) $v
                    else $acc
                  }
                }

              if (stableValues.size <= 8 && stableValues.foldLeft(0)(_ + _._2.length) <= 64) {
                genReadCollisions(stableValueInfos)
              } else {
                val hashCode = (v: ((Expr[E], String), Int)) => JsonReader.toHashCode(v._1._2.toCharArray, v._1._2.length)
                val cases = groupByOrdered(stableValueInfos)(hashCode).map { case (hash, vs) =>
                  val sym = Symbol.newBind(Symbol.spliceOwner, s"b$hash", Flags.EmptyFlags, intTpe)
                  CaseDef(Bind(sym, Literal(IntConstant(hash))), None, genReadCollisions(vs).asTerm)
                } :+ CaseDef(Wildcard(), None, slow.asTerm)
                Match('{ $in.charBufToHashCode($l) }.asTerm, cases.toList).asExpr.asInstanceOf[Expr[E]]
              }
            }

            '{
              val fs = {
                val fs0 = $stable.asInstanceOf[Array[Array[Boolean]]](0)
                if (fs0 != null) fs0
                else $stableInit
              }
              if (fs == null) $slow
              else ${genReadStable('fs)}
            }.asTerm
          }
        }
      }
      ref
    }), args).asExpr.asInstanceOf[Expr[E]]

  private def getJavaEnumInfo(tpe: TypeRepr): JavaEnumInfo = typeInfos.getOrElseUpdate(tpe, {
    val classSym = tpe.classSymbol.get
    var hasTransformed = false
    var doEncoding = false
    // Java enums compiled for Java 17+ have anonymous classes of values with bodies among children
    val values = classSym.children.filter(_.isTerm).map { sym =>
      val name = sym.name
      val transformed = namedValueOfSymbol(sym, sym.termRef).getOrElse(cfg.javaEnumValueNameMapper(name).getOrElse(name))
      hasTransformed |= name != transformed
      doEncoding |= isEncodingRequired(transformed)
      new JavaEnumValueInfo(sym, transformed)
    }
    val nameCollisions = duplicated(values.map(_.name))
    if (nameCollisions.nonEmpty) {
      val formattedCollisions = nameCollisions.mkString("'", "', '", "'")
      fail(s"Duplicated JSON value(s) defined for '${tpe.show}': $formattedCollisions. Values are " +
        s"derived from value names of the enum that are mapped by the '${Type.show[CodecMakerConfig]}" +
        s".javaEnumValueNameMapper' function. Result values should be unique per enum class. All names: $values")
    }
    new JavaEnumInfo(values, hasTransformed, doEncoding)
  }).asInstanceOf[JavaEnumInfo]

  private def genReadJavaEnumValue[E: Type](enumInfo: JavaEnumInfo, unexpectedEnumValueHandler: Expr[E],
                                            in: Expr[JsonReader], l: Expr[Int])(using Quotes): Expr[E] =
    genMatchCharBuf(enumInfo.valueInfos.map(e => (e.name, Ref(e.value))), unexpectedEnumValueHandler, in, l)

  // Generates selection of the value by its name that is stored in the internal char buffer
  private def genMatchCharBuf[E: Type](values: List[(String, Term)], unexpectedValueHandler: Expr[E],
                                       in: Expr[JsonReader], l: Expr[Int])(using Quotes): Expr[E] = {
    def genReadCollisions(vs: collection.Seq[(String, Term)]): Expr[E] =
      vs.foldRight(unexpectedValueHandler) { case ((name, value), acc) => '{
        if ($in.isCharBufEqualsTo($l, ${Expr(name)})) ${value.asExpr.asInstanceOf[Expr[E]]}
        else $acc
      }}

    if (values.size <= 8 && values.foldLeft(0)(_ + _._1.length) <= 64) genReadCollisions(values)
    else {
      val cases = groupByOrdered(values)(v => JsonReader.toHashCode(v._1.toCharArray, v._1.length)).map { case (hash, vs) =>
        val sym = Symbol.newBind(Symbol.spliceOwner, s"b$hash", Flags.EmptyFlags, intTpe)
        CaseDef(Bind(sym, Literal(IntConstant(hash))), None, genReadCollisions(vs).asTerm)
      } :+ CaseDef(Wildcard(), None, unexpectedValueHandler.asTerm)
      Match('{ $in.charBufToHashCode($l) }.asTerm, cases.toList).asExpr.asInstanceOf[Expr[E]]
    }
  }

  private def genMatchStringLiteral[T: Type](tpe: TypeRepr, in: Expr[JsonReader], l: Expr[Int])(using Quotes): Expr[T] =
    genMatchCharBuf[T](unionTypes(tpe).distinct.collect {
      case ConstantType(c @ StringConstant(v)) => (v, Literal(c))
    }, '{ $in.enumValueError($l) }, in, l)

  // Generates checking that the parsed value is one of literals of the union
  private def genMatchLiteral[T: Type, W: Type](tpe: TypeRepr, readVal: Expr[W], in: Expr[JsonReader])(using Quotes): Expr[T] = '{
    val x = $readVal
    ${
      unionTypes(tpe).distinct.foldRight('{ $in.enumValueError(x.toString) }.asInstanceOf[Expr[T]]) {
        case (ConstantType(c), acc) =>
          '{ if (${genEqualsToLiteral('x.asTerm, c)}) ${Literal(c).asExpr.asInstanceOf[Expr[T]]} else $acc }
        case _ => cannotFindValueCodecError(tpe)
      }
    }
  }

  private def genEqualsToLiteral(x: Term, c: Constant)(using Quotes): Expr[Boolean] =
    Select.overloaded(x, "==", Nil, Literal(c) :: Nil).asExpr.asInstanceOf[Expr[Boolean]]

  // Generates selection of the literal of the union that is equal to the provided value to write it
  private def genWriteLiteral[T: Type](tpe: TypeRepr, x: Expr[T], writeLiteral: Quotes ?=> TypeRepr => Expr[Unit])
                                      (using Quotes): Expr[Unit] = {
    val types = unionTypes(tpe).distinct
    types.head.widen.asType match
      case '[w] => '{
        val v = $x.asInstanceOf[w]
        ${
          types.init.foldRight(writeLiteral(types.last)) {
            case (cTpe @ ConstantType(c), acc) =>
              '{ if (${genEqualsToLiteral('v.asTerm, c)}) ${writeLiteral(cTpe)} else $acc }
            case _ => cannotFindValueCodecError(tpe)
          }
        }
      }
  }

  private def isEncodingRequiredForUnion(tpe: TypeRepr): Boolean = unionTypes(tpe).exists {
    case ConstantType(StringConstant(v)) => isEncodingRequired(v)
    case _ => true
  }

  private def getNamedTupleInfo(tpe: TypeRepr): NamedTupleInfo = typeInfos.getOrElseUpdate(tpe, {
    tpe match
      case AppliedType(_, List(tpe1, tpe2)) =>
        val nTpe = tpe1.dealias
        var tTpe = tpe2.dealias
        // Borrowed from an amazing work of Aleksander Rainko: https://github.com/arainko/ducktape/blob/8d779f0303c23fd45815d3574467ffc321a8db2b/ducktape/src/main/scala/io/github/arainko/ducktape/internal/Structure.scala#L188-L199
        val nTypeArgs =
          if (isGenericTuple(nTpe)) genericTupleTypeArgs(nTpe)
          else typeArgs(nTpe)
        var tTypeArgs =
          if (isGenericTuple(tTpe)) {
            val typeArgs = genericTupleTypeArgs(tTpe)
            tTpe = normalizeGenericTuple(typeArgs)
            typeArgs
          } else typeArgs(tTpe)
        var i = -1
        new NamedTupleInfo(tpe, tTpe, tTypeArgs, List(nTypeArgs.zip(tTypeArgs).map {
          case (ConstantType(StringConstant(name)), fTpe) =>
            i += 1
            val mappedName = cfg.fieldNameMapper(name).getOrElse(name)
            new FieldInfo(Symbol.noSymbol, mappedName, Symbol.noSymbol, None, fieldType(fTpe), false, false, i)
          case _ => fail(s"Cannot extract names for '${tpe.show}'.")
        }))
  }).asInstanceOf[NamedTupleInfo]

  private def isStatic(sym: Symbol): Boolean = sym.isPackageDef || sym.flags.is(Flags.Module) && isStatic(sym.owner)

  private def hasNonStaticThis(prefix: TypeRepr): Boolean = prefix match
    case ThisType(tpe) => !isStatic(tpe.typeSymbol)
    case TermRef(pre, _) => hasNonStaticThis(pre)
    case _ => false

  private def hasThisTypeMember(tpe: TypeRepr): Boolean = tpe match
    case TypeRef(_: ThisType, _) if !tpe.typeSymbol.isClassDef => true
    case TypeRef(pre, _) => hasNonStaticThis(pre)
    case TermRef(pre, _) => hasNonStaticThis(pre)
    case AppliedType(tycon, args) => hasThisTypeMember(tycon) || args.exists(hasThisTypeMember)
    case _ => false

  private def getClassInfo(tpe: TypeRepr): ClassInfo = typeInfos.getOrElseUpdate(tpe, {
    def supportedTransientTypeNames: String =
      if (cfg.scalaTransientSupport) s"'${transientTpe.show}' (or '${TypeRepr.of[scala.transient].show}')"
      else s"'${transientTpe.show}'"

    val tpeTypeArgs = typeArgs(tpe)
    val tpeClassSym = tpe.classSymbol.get
    val primaryConstructor = tpeClassSym.primaryConstructor
    val caseFields = tpeClassSym.caseFields
    var fieldMembers: List[Symbol] = null
    var companionRefAndClass: (Term, Symbol) = null
    var methodMembers: List[Symbol] = null
    var i = 0 // default method index is counted through all parameter lists

    def createFieldInfos(params: List[Symbol], typeParams: List[Symbol], fieldIndex: Boolean => Int): List[FieldInfo] = params.map {
      symbol =>
        i += 1
        val name = symbol.name
        val getterOrField = caseFields.find(_.name == name) match
          case Some(caseField) => caseField
          case _ =>
            if (fieldMembers eq null) fieldMembers = tpeClassSym.fieldMembers
            fieldMembers.find(_.name == name) match
              case Some(fieldMember) => fieldMember
              case _ =>
                if (methodMembers eq null) methodMembers = tpeClassSym.methodMembers
                methodMembers.find(x => x.flags.is(Flags.FieldAccessor) && x.name == name) match
                  case Some(methodMember) => methodMember
                  case _ => Symbol.noSymbol
        if (!getterOrField.exists || getterOrField.flags.is(Flags.PrivateLocal)) {
          fail(s"Getter or field '$name' of '${tpe.show}' is private. It should be defined as 'val' or 'var' in the primary constructor.")
        }
        var fieldTpe = tpe.memberType(symbol).dealias
        // Types of class members are seen from `tpe`, so abstract type members resolved in a self-type are resolved too,
        // and classes nested in other classes are referred by paths that are accessible from the place of the macro call
        if (getterOrField.isValDef && hasThisTypeMember(fieldTpe)) fieldTpe = tpe.memberType(getterOrField).dealias
        if (tpeTypeArgs ne Nil) fieldTpe = fieldTpe.substituteTypes(typeParams, tpeTypeArgs)
        fieldTpe match
          case _: TypeLambda =>
            fail(s"Type lambdas are not supported for type '${tpe.show}' with field type for $name '${fieldTpe.show}'")
          case _: TypeBounds =>
            fail(s"Type bounds are not supported for type '${tpe.show}' with field type for $name '${fieldTpe.show}'")
          case _ =>
        var named: Option[Term] = None
        var isStringified: Boolean = false
        var isTransient: Boolean = false
        getterOrField.annotations.foreach { annotation =>
          val aTpe = annotation.tpe
          if (aTpe =:= namedTpe) {
            if (named eq None) named = new Some(annotation)
            else fail(s"Duplicated '${namedTpe.show}' defined for '$name' of '${tpe.show}'.")
          } else if (aTpe =:= stringifiedTpe) {
            if (isStringified) warn(s"Duplicated '${stringifiedTpe.show}' defined for '$name' of '${tpe.show}'.")
            isStringified = true
          } else if (aTpe =:= transientTpe || (cfg.scalaTransientSupport && aTpe =:= TypeRepr.of[scala.transient])) {
            if (isTransient) warn(s"Duplicated $supportedTransientTypeNames defined for '$name' of '${tpe.show}'.")
            isTransient = true
          }
        }
        if (((named ne None) || isStringified) && isTransient) {
          warn(s"Both $supportedTransientTypeNames and '${namedTpe.show}' or " +
            s"$supportedTransientTypeNames and '${stringifiedTpe.show}' defined for '$name' of '${tpe.show}'.")
        }
        // Default values of transient fields are required to construct instances even when `requireDefaultFields` is on
        val defaultValue = if ((!cfg.requireDefaultFields || isTransient) && symbol.flags.is(Flags.HasDefault)) new Some({
          if (companionRefAndClass eq null) {
            val typeSymbol = tpe.typeSymbol
            val companionModule = typeSymbol.companionModule
            val companionRef = (tpe match
              case AppliedType(tycon, _) => tycon
              case _ => tpe
            ) match // use the prefix of the class type to avoid `this` references to enclosing traits
              case TypeRef(_: NoPrefix, _) => Ref(companionModule)
              case TypeRef(pre, _) => Ident(TermRef(pre, companionModule.name))
              case _ => Ref(companionModule)
            companionRefAndClass = (companionRef, typeSymbol.companionClass)
          }
          val methodSymbol = companionRefAndClass._2.declaredMethod("$lessinit$greater$default$" + i).head
          val dvSelectNoTypes = Select(companionRefAndClass._1, methodSymbol)
          // Value parameters of default methods for non-first parameter lists are applied by `genDefaultValue`
          methodSymbol.paramSymss match
            case (tp :: _) :: _ if tp.isTypeParam => TypeApply(dvSelectNoTypes, tpeTypeArgs.map(Inferred(_)))
            case _ => dvSelectNoTypes
        }) else None
        val mappedName = namedValueOpt(named, tpe) match
          case Some(name1) => name1
          case _ => cfg.fieldNameMapper(name) match
            case Some(name2) => name2
            case _ => name
        val index = fieldIndex(isTransient)
        new FieldInfo(symbol, mappedName, getterOrField, defaultValue, fieldType(fieldTpe), isTransient, isStringified, index)
      }

    val fieldIndex: Boolean => Int = {
      var i = -1
      (isTransient: Boolean) =>
        if (!isTransient) i += 1
        i
    }
    new ClassInfo(tpe, tpeTypeArgs, primaryConstructor, primaryConstructor.paramSymss match {
      case tps :: pss if tps.exists(_.isTypeParam) => pss.map(ps => createFieldInfos(ps, tps, fieldIndex))
      case pss => pss.map(ps => createFieldInfos(ps, Nil, fieldIndex))
    })
  }).asInstanceOf[ClassInfo]

  private def isValueClass(tpe: TypeRepr): Boolean = !isConstType(tpe) && !isNullable(tpe) && isNonAbstractScalaClass(tpe) &&
    (tpe <:< anyValTpe || cfg.inlineOneValueClasses && !isCollection(tpe) && getClassInfo(tpe).fields.size == 1)

  // Inlined one value classes can have transient fields with default values, so for them the only non-transient field
  // is used to get the value, and transient fields are initialized by default values during construction
  private def valueClassValueSymbol(tpe: TypeRepr): Symbol =
    if (tpe <:< anyValTpe) tpe.typeSymbol.fieldMembers.head
    else getClassInfo(tpe).fields.head.getterOrField

  private def valueClassValueType(tpe: TypeRepr): TypeRepr =
    if (tpe <:< anyValTpe) tpe.memberType(valueClassValueSymbol(tpe)).dealias
    else getClassInfo(tpe).fields.head.resolvedTpe

  private def genNewValueClass(tpe: TypeRepr, value: Term): Term =
    val classInfo = getClassInfo(tpe)
    val paramLists = classInfo.paramLists
    if (paramLists.exists(_.exists(_.isTransient))) {
      val sym = symbol("v", valueClassValueType(tpe))
      val stats = new mutable.ListBuffer[Statement]
      stats.addOne(ValDef(sym, new Some(value.changeOwner(sym))))
      val argss = genParamValues(paramLists, tpe, stats, (_, _) => Ref(sym))
      Block(stats.toList, classInfo.genNew(argss))
    } else classInfo.genNew(genParamValues(paramLists, tpe, null, (_, _) => value))

  // Generates values for all params of the primary constructor using provided values for non-transient fields, that can
  // use values of params from preceding parameter lists, and default values for transient fields. If `stats` is not
  // `null` then default values of transient fields are evaluated once in the order of params and stored in local
  // values, to pass the same values to the constructor and to default methods of the following parameter lists
  private def genParamValues(paramLists: List[List[FieldInfo]], tpe: TypeRepr, stats: mutable.ListBuffer[Statement],
                             nonTransientValue: (FieldInfo, List[List[Term]]) => Term): List[List[Term]] =
    var reversedArgss: List[List[Term]] = Nil
    paramLists.foreach { params =>
      reversedArgss = params.map { fieldInfo =>
        if (fieldInfo.isTransient) {
          val defaultValue = genDefaultValue(fieldInfo, reversedArgss)
            .getOrElse(fail(s"Transient field '${fieldInfo.symbol.name}' in class '${tpe.show}' should have default value."))
          if (stats eq null) defaultValue
          else {
            val sym = symbol(freshName("_t"), fieldInfo.resolvedTpe)
            stats.addOne(ValDef(sym, new Some(defaultValue.changeOwner(sym))))
            Ref(sym)
          }
        } else nonTransientValue(fieldInfo, reversedArgss)
      } :: reversedArgss
    }
    reversedArgss.reverse

  // Generates default values for non-transient fields (indexed in the order of fields) using values of params from
  // preceding parameter lists
  private def genDefaultValues(paramLists: List[List[FieldInfo]], argss: List[List[Term]]): mutable.ArrayBuffer[Option[Term]] =
    val defaultValues = new mutable.ArrayBuffer[Option[Term]]
    var reversedPrecedingArgss: List[List[Term]] = Nil
    var restArgss = argss
    paramLists.foreach { params =>
      params.foreach { fieldInfo =>
        if (!fieldInfo.isTransient) defaultValues.addOne(genDefaultValue(fieldInfo, reversedPrecedingArgss))
      }
      reversedPrecedingArgss = restArgss.head :: reversedPrecedingArgss
      restArgss = restArgss.tail
    }
    defaultValues

  // Default methods for params from non-first parameter lists accept values of params from all preceding parameter lists
  private def genDefaultValue(fieldInfo: FieldInfo, reversedPrecedingArgss: List[List[Term]]): Option[Term] =
    def genApply(fun: Term, reversedArgss: List[List[Term]]): Term = reversedArgss match
      case args :: rest => Apply(genApply(fun, rest), args)
      case _ => fun

    fieldInfo.defaultValue match
      case Some(dv) => new Some(genApply(dv, reversedPrecedingArgss))
      case _ => None

  // Returns a type of the child class, object, or enum value that is accessible from the place of the macro call: `this`
  // references to classes and objects are replaced by the prefix of the parent type if they enclose it, or by paths to
  // these objects otherwise
  private def adtChildType(tpe: TypeRepr, child: Symbol): TypeRepr = {
    @tailrec
    def parentPrefix(tpe: TypeRepr, sym: Symbol, owner: Symbol): Option[TypeRepr] = (tpe.baseType(sym) match
      case AppliedType(tycon, _) => tycon
      case baseTpe => baseTpe
    ) match
      case TypeRef(pre, _) if pre.isSingleton =>
        if (pre.derivesFrom(owner)) new Some(pre)
        else if (sym.owner.isClassDef) parentPrefix(pre, sym.owner, owner)
        else None
      case _ => None

    def ownerPath(owner: Symbol): TypeRepr = parentPrefix(tpe, tpe.typeSymbol, owner).getOrElse {
      if (owner.flags.is(Flags.Module)) {
        val module = owner.companionModule
        if (owner.owner.isClassDef) ownerPath(owner.owner).select(module)
        else module.termRef
      } else This(owner).tpe
    }

    val owner = child.owner
    if (owner.isClassDef && !isStatic(owner)) ownerPath(owner).select(child)
    else if (child.isType) child.typeRef
    else Ref(child).tpe
  }

  private def adtChildren(tpe: TypeRepr): Seq[TypeRepr] = {
    def resolveParentTypeArg(child: Symbol, fromNudeChildTarg: TypeRepr, parentTarg: TypeRepr,
                             binding: Map[String, TypeRepr]): Map[String, TypeRepr] = {
      val typeSymbol = fromNudeChildTarg.typeSymbol
      if (typeSymbol.isTypeParam) { // TODO: check for paramRef instead ?
        val paramName = typeSymbol.name
        binding.get(paramName) match
          case None => binding.updated(paramName, parentTarg)
          case Some(oldBinding) =>
            if (oldBinding =:= parentTarg) binding
            else fail(s"Type parameter $paramName in class ${child.name} appeared in the constructor of " +
              s"${tpe.show} two times differently, with ${oldBinding.show} and ${parentTarg.show}")
      } else if (fromNudeChildTarg <:< parentTarg) binding // TODO: assure parentTag is covariant, get covariance from type parameters
      else {
        (fromNudeChildTarg, parentTarg) match
          case (AppliedType(ctycon, ctargs), AppliedType(ptycon, ptargs)) =>
            ctargs.zip(ptargs).foldLeft(resolveParentTypeArg(child, ctycon, ptycon, binding)) { (b, e) =>
              resolveParentTypeArg(child, e._1, e._2, b)
            }
          case _ => fail(s"Failed unification of type parameters of ${tpe.show} from child $child - " +
            s"${fromNudeChildTarg.show} and ${parentTarg.show}")
      }
    }

    def resolveParentTypeArgs(child: Symbol, nudeChildParentTags: List[TypeRepr], parentTags: List[TypeRepr],
                              binding: Map[String, TypeRepr]): Map[String, TypeRepr] =
      nudeChildParentTags.zip(parentTags).foldLeft(binding)((b, e) => resolveParentTypeArg(child, e._1, e._2, b))

    val typeSymbol = tpe.typeSymbol
    typeSymbol.children.map { sym =>
      if (sym.isType) {
        if (
            sym.name == "<local child>" // Scala 2 anonymous class that extends the typeSymbol type
            || sym == typeSymbol // Scala 3 anonymous class that extends the typeSymbol type
          )
            fail(s"Local child symbols are not supported, please consider change '${tpe.show}' or implement a " +
              "custom implicitly accessible codec")
        val nudeSubtype = adtChildType(tpe, sym)
        val tpeArgsFromChild = typeArgs(nudeSubtype.baseType(typeSymbol))
        nudeSubtype.memberType(sym.primaryConstructor) match
          case _: MethodType => nudeSubtype
          case PolyType(names, _, resPolyTp) =>
            val tpBinding = resolveParentTypeArgs(sym, tpeArgsFromChild, typeArgs(tpe), Map.empty)
            val ctArgs = names.map { name =>
              tpBinding.getOrElse(name, fail(s"Type parameter '$name' of '$sym' can't be deduced from " +
                s"type arguments of '${tpe.show}'. Please provide a custom implicitly accessible codec for it."))
            }
            val polyRes = resPolyTp match
              case MethodType(_, _, resTp) => resTp
              case other => other // assumes no multiple type parameter lists
            if (ctArgs.isEmpty) polyRes
            else polyRes match
              case AppliedType(base, _) => base.appliedTo(ctArgs)
              case AnnotatedType(AppliedType(base, _), annot) => AnnotatedType(base.appliedTo(ctArgs), annot)
              case _ => polyRes.appliedTo(ctArgs)
          case other => fail(s"Primary constructor for '${tpe.show}' is not 'MethodType' or 'PolyType' but '$other''")
      } else if (sym.isTerm) adtChildType(tpe, sym)
      else fail("Only concrete (no free type parameters) Scala classes & objects are supported for ADT leaf classes. " +
        s"Please consider using of them for ADT with base '${tpe.show}' or provide a custom implicitly accessible codec for the ADT base.")
    }
  }

  private def adtLeafClasses(adtBaseTpe: TypeRepr): Seq[TypeRepr] = {
    val seen = new mutable.HashSet[TypeRepr]
    val subTypes = new mutable.ListBuffer[TypeRepr]

    def collectRecursively(tpe: TypeRepr): Unit =
      adtChildren(tpe).foreach { subTpe =>
        if (isEnumOrModuleValue(subTpe)) {
          if (seen.add(subTpe)) subTypes.addOne(subTpe)
        } else if (isSealedClass(subTpe)) collectRecursively(subTpe)
        else if (isValueClass(subTpe)) {
          fail("'AnyVal' and one value classes with 'CodecMakerConfig.withInlineOneValueClasses(true)' are not " +
            s"supported as leaf classes for ADT with base '${adtBaseTpe.show}'.")
        } else if (isNonAbstractScalaClass(subTpe)) {
          if (seen.add(subTpe)) subTypes.addOne(subTpe)
        } else fail((if (subTpe.typeSymbol.flags.is(Flags.Abstract) || subTpe.typeSymbol.flags.is(Flags.Trait)) {
          "Only sealed intermediate traits or abstract classes are supported."
        } else {
          "Only concrete (no free type parameters) Scala classes & objects are supported for ADT leaf classes."
        }) + s" Please consider using of them for ADT with base '${adtBaseTpe.show}' or provide a custom implicitly accessible codec for the ADT base.")
      }
      if (isNonAbstractScalaClass(tpe)) {
        if (seen.add(tpe)) subTypes.addOne(tpe)
      }


    collectRecursively(adtBaseTpe)
    if (subTypes.isEmpty) fail(s"Cannot find leaf classes for ADT base '${adtBaseTpe.show}'. " +
      "Please add them or provide a custom implicitly accessible codec for the ADT base.")
    subTypes.toList
  }

  private def genIsExpectedKey(in: Expr[JsonReader], name: String)(using Quotes): Expr[Boolean] =
    if (isEncodingRequired(name)) '{ $in.isCharBufEqualsTo($in.readKeyAsCharBuf(), ${Expr(name)}) }
    else '{ // Fast path: match non-escaped bytes of the key without parsing it to the char buffer
      val l = $in.readKeyAsCharBufOrNonEscapedAsciiMatch(${Expr(name)})
      l < 0 || $in.isCharBufEqualsTo(l, ${Expr(name)})
    }

  private def genReadLiteralUnionKey[T: Type](tpe: TypeRepr, in: Expr[JsonReader])(using Quotes): Expr[T] =
    unionTypes(tpe).head match
      case ConstantType(StringConstant(_)) => '{
        val l = $in.readKeyAsCharBuf()
        ${genMatchStringLiteral[T](tpe, in, 'l)}
      }
      case ConstantType(BooleanConstant(_)) => genMatchLiteral(tpe, '{ $in.readKeyAsBoolean() }, in)
      case ConstantType(IntConstant(_)) => genMatchLiteral(tpe, '{ $in.readKeyAsInt() }, in)
      case ConstantType(LongConstant(_)) => genMatchLiteral(tpe, '{ $in.readKeyAsLong() }, in)
      case ConstantType(FloatConstant(_)) => genMatchLiteral(tpe, '{ $in.readKeyAsFloat() }, in)
      case ConstantType(DoubleConstant(_)) => genMatchLiteral(tpe, '{ $in.readKeyAsDouble() }, in)
      case ConstantType(CharConstant(_)) => genMatchLiteral(tpe, '{ $in.readKeyAsChar() }, in)
      case _ => cannotFindKeyCodecError(tpe)

  private def genReadKey[T: Type](types: List[TypeRepr], in: Expr[JsonReader])(using Quotes): Expr[T] = {
    val tpe = types.head
    val implKeyCodec = findImplicitKeyCodec(tpe)
    if (implKeyCodec.isDefined) '{ ${implKeyCodec.get}.decodeKey($in) }
    else if (isOpaque(tpe)) {
      val sTpe = opaqueDealias(tpe)
      sTpe.asType match { case '[s] => '{ ${genReadKey[s](sTpe :: types.tail, in)}.asInstanceOf[T] } }
    } else if (isLiteralUnion(tpe)) genReadLiteralUnionKey[T](tpe, in)
    else if (isUnion(tpe)) {
      val tpe1 = unionKeyType(tpe)
      tpe1.asType match { case '[t1] => '{ ${genReadKey[t1](tpe1 :: types.tail, in)}.asInstanceOf[T] } }
    } else if (tpe =:= stringTpe) '{ $in.readKeyAsString() }
    else if (tpe =:= booleanTpe) '{ $in.readKeyAsBoolean() }
    else if (tpe =:= byteTpe) '{ $in.readKeyAsByte() }
    else if (tpe =:= shortTpe) '{ $in.readKeyAsShort() }
    else if (tpe =:= intTpe) '{ $in.readKeyAsInt() }
    else if (tpe =:= longTpe) '{ $in.readKeyAsLong() }
    else if (tpe =:= floatTpe) '{ $in.readKeyAsFloat() }
    else if (tpe =:= doubleTpe) '{ $in.readKeyAsDouble() }
    else if (tpe =:= charTpe) '{ $in.readKeyAsChar() }
    else if (tpe =:= TypeRepr.of[java.lang.Boolean]) '{ java.lang.Boolean.valueOf($in.readKeyAsBoolean()) }
    else if (tpe =:= TypeRepr.of[java.lang.Byte]) '{ java.lang.Byte.valueOf($in.readKeyAsByte()) }
    else if (tpe =:= TypeRepr.of[java.lang.Short]) '{ java.lang.Short.valueOf($in.readKeyAsShort()) }
    else if (tpe =:= TypeRepr.of[java.lang.Integer]) '{ java.lang.Integer.valueOf($in.readKeyAsInt()) }
    else if (tpe =:= TypeRepr.of[java.lang.Long]) '{ java.lang.Long.valueOf($in.readKeyAsLong()) }
    else if (tpe =:= TypeRepr.of[java.lang.Float]) '{ java.lang.Float.valueOf($in.readKeyAsFloat()) }
    else if (tpe =:= TypeRepr.of[java.lang.Double]) '{ java.lang.Double.valueOf($in.readKeyAsDouble()) }
    else if (tpe =:= TypeRepr.of[java.lang.Character]) '{ java.lang.Character.valueOf($in.readKeyAsChar()) }
    else if (tpe =:= TypeRepr.of[BigInt]) '{ $in.readKeyAsBigInt(${Expr(cfg.bigIntDigitsLimit)}) }
    else if (tpe =:= TypeRepr.of[BigDecimal]) {
      val mc = withMathContextFor(cfg.bigDecimalPrecision)
      '{ $in.readKeyAsBigDecimal($mc, ${Expr(cfg.bigDecimalScaleLimit)}, ${Expr(cfg.bigDecimalDigitsLimit)}) }
    } else if (tpe =:= TypeRepr.of[java.util.UUID]) '{ $in.readKeyAsUUID() }
    else if (tpe =:= TypeRepr.of[Duration]) '{ $in.readKeyAsDuration() }
    else if (tpe =:= TypeRepr.of[Instant]) '{ $in.readKeyAsInstant() }
    else if (tpe =:= TypeRepr.of[LocalDate]) '{ $in.readKeyAsLocalDate() }
    else if (tpe =:= TypeRepr.of[LocalDateTime]) '{ $in.readKeyAsLocalDateTime() }
    else if (tpe =:= TypeRepr.of[LocalTime]) '{ $in.readKeyAsLocalTime() }
    else if (tpe =:= TypeRepr.of[MonthDay]) '{ $in.readKeyAsMonthDay() }
    else if (tpe =:= TypeRepr.of[OffsetDateTime]) '{ $in.readKeyAsOffsetDateTime() }
    else if (tpe =:= TypeRepr.of[OffsetTime]) '{ $in.readKeyAsOffsetTime() }
    else if (tpe =:= TypeRepr.of[Period]) '{ $in.readKeyAsPeriod() }
    else if (tpe =:= TypeRepr.of[Year]) '{ $in.readKeyAsYear() }
    else if (tpe =:= TypeRepr.of[YearMonth]) '{ $in.readKeyAsYearMonth() }
    else if (tpe =:= TypeRepr.of[ZonedDateTime]) '{ $in.readKeyAsZonedDateTime() }
    else if (tpe =:= TypeRepr.of[ZoneId]) '{ $in.readKeyAsZoneId() }
    else if (tpe =:= TypeRepr.of[ZoneOffset]) '{ $in.readKeyAsZoneOffset() }
    else if ({
      checkRecursionInTypes(types)
      isValueClass(tpe) && checkNestedKeyDerivation(tpe)
    }) {
      val vtpe = valueClassValueType(tpe)
      vtpe.asType match
        case '[vt] => genNewValueClass(tpe, genReadKey[vt](vtpe :: types, in).asTerm).asExpr
    } else if (tpe <:< TypeRepr.of[Enumeration#Value] && checkNestedKeyDerivation(tpe)) {
      if (cfg.useScalaEnumValueId) '{
        val i = $in.readKeyAsInt()
        val x = ${genScala2EnumerationLookup[T & Enumeration#Value](tpe, 'i.asTerm :: Nil)}
        if (x == null) $in.enumValueError(i.toString)
        x
      } else '{
        val l = $in.readKeyAsCharBuf()
        val x = ${genScala2EnumerationLookup[T & Enumeration#Value](tpe, in.asTerm :: 'l.asTerm :: Nil)}
        if (x == null) $in.enumValueError(l)
        x
      }
    } else if (isJavaEnum(tpe) && checkNestedKeyDerivation(tpe)) {
      '{
        val l = $in.readKeyAsCharBuf()
        ${genReadJavaEnumValue(getJavaEnumInfo(tpe), '{ $in.enumValueError(l) }, in, 'l)}
      }
    } else if (isConstType(tpe)) {
      tpe match
        case ConstantType(StringConstant(v)) =>
          '{ if (!${genIsExpectedKey(in, v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(BooleanConstant(v)) =>
          '{ if ($in.readKeyAsBoolean() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(ByteConstant(v)) =>
          '{ if ($in.readKeyAsByte() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(ShortConstant(v)) =>
          '{ if ($in.readKeyAsShort() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(IntConstant(v)) =>
          '{ if ($in.readKeyAsInt() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(LongConstant(v)) =>
          '{ if ($in.readKeyAsLong() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(FloatConstant(v)) =>
          '{ if ($in.readKeyAsFloat() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(DoubleConstant(v)) =>
          '{ if ($in.readKeyAsDouble() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case ConstantType(CharConstant(v)) =>
          '{ if ($in.readKeyAsChar() != ${Expr(v)}) $in.decodeError(${Expr(s"expected key: \"$v\"")}); ${Expr(v)} }
        case _ => cannotFindKeyCodecError(tpe)
    } else if (isDecimal64(tpe)) '{ Decimal64.fromUnderlying($in.readKeyAsDecimal64()).asInstanceOf[T] }
    else if (isTypeRef(tpe)) {
      val sTpe = typeRefDealias(tpe)
      sTpe.asType match { case '[s] => '{ ${genReadKey[s](sTpe :: types.tail, in)}.asInstanceOf[T] } }
    } else cannotFindKeyCodecError(tpe)
  }.asInstanceOf[Expr[T]]

  private def genReadNullOrTokenError[C: Type](default: Expr[C], t: Expr[Byte], in: Expr[JsonReader])(using Quotes): Expr[C] =
    if (cfg.allowNullForCollections) '{ $in.readNullOrTokenError($default, $t) }
    else '{ $in.readNullOrTokenError(null.asInstanceOf[C], $t) }

  // Generates reading of a JSON array to an array in a local mutable variable that is passed to `readVal` and `result`
  // with a function that generates resizing of the array to the new length with copying of the given number of values
  private def genReadArray[A: Type, C: Type](newArray: Quotes ?=> Expr[Int] => Expr[Array[A]], useArraycopy: Boolean,
                                             copyOf: Quotes ?=> (Expr[Array[A]], Expr[Int]) => Expr[Array[A]],
                                             readVal: Quotes ?=> (Expr[Array[A]], Expr[Int], Expr[Int], (Expr[Int], Expr[Int]) => Expr[Unit]) => Expr[Unit],
                                             default: Expr[C],
                                             result: Quotes ?=> (Expr[Array[A]], Expr[Int], Expr[Int], (Expr[Int], Expr[Int]) => Expr[Unit]) => Expr[C],
                                             in: Expr[JsonReader])(using Quotes): Expr[C] =
    withMutableArray[A, C] { (x, setX) =>
    withMutableArray[A, C] { (ox, setOx) =>
      def resize(newLen: Expr[Int], copyLen: Expr[Int])(using Quotes): Expr[Unit] =
        if (useArraycopy) '{
          ${setOx(x)}
          ${setX(newArray(newLen))}
          java.lang.System.arraycopy($ox, 0, $x, 0, $copyLen)
        } else setX(copyOf(x, newLen))

      '{
        if ($in.isNextToken('[')) {
          if ($in.isNextToken(']')) $default
          else {
            $in.rollbackToken()
            var l = 8
            ${setX(newArray('l))}
            var i = 0
            while ({
              ${readVal(x, 'i, 'l, resize)}
              i += 1
              $in.isNextToken(',')
            }) ()
            if ($in.isCurrentToken(']')) ${result(x, 'i, 'l, resize)}
            else $in.arrayEndOrCommaError()
          }
        } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
      }
    }
    }

  private def genReadCollection[B: Type, C: Type](newBuilder: Expr[B], readVal: Quotes ?=> Expr[B] => Expr[Unit],
                                                  default: Expr[C], result: Quotes ?=> Expr[B] => Expr[C],
                                                  in: Expr[JsonReader])(using Quotes): Expr[C] = '{
    if ($in.isNextToken('[')) {
      if ($in.isNextToken(']')) $default
      else {
        $in.rollbackToken()
        val x = $newBuilder
        while ({
          ${readVal('x)}
          $in.isNextToken(',')
        }) ()
        if ($in.isCurrentToken(']')) ${result('x)}
        else $in.arrayEndOrCommaError()
      }
    } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
  }

  private def genReadSet[B: Type, C: Type](newBuilder: Expr[B], readVal: Quotes ?=> Expr[B] => Expr[Unit], default: Expr[C],
                                           result: Quotes ?=> Expr[B] => Expr[C], in: Expr[JsonReader])(using Quotes): Expr[C] =
    if (cfg.setMaxInsertNumber == Int.MaxValue) genReadCollection(newBuilder, readVal, default, result, in)
    else '{
      if ($in.isNextToken('[')) {
        if ($in.isNextToken(']')) $default
        else {
          $in.rollbackToken()
          var x = $newBuilder
          var i = 0
          while ({
            ${readVal('x)}
            i += 1
            if (i > ${Expr(cfg.setMaxInsertNumber)}) $in.decodeError("too many set inserts")
            $in.isNextToken(',')
          }) ()
          if ($in.isCurrentToken(']')) ${result('x)}
          else $in.arrayEndOrCommaError()
        }
      } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
    }

  private def genReadMap[B: Type, C: Type](newBuilder: Expr[B], readKV: Quotes ?=> Expr[B] => Expr[Unit],
                                           result: Quotes ?=> Expr[B] => Expr[C], in: Expr[JsonReader],
                                           default: Expr[C])(using Quotes): Expr[C] =
    if (cfg.mapMaxInsertNumber == Int.MaxValue) '{
      if ($in.isNextToken('{')) {
        if ($in.isNextToken('}')) $default
        else {
          $in.rollbackToken()
          var x = $newBuilder
          while ({
            ${readKV('x)}
            $in.isNextToken(',')
          }) ()
          if ($in.isCurrentToken('}')) ${result('x)}
          else $in.objectEndOrCommaError()
        }
      } else ${genReadNullOrTokenError(default, Expr('{'.toByte), in)}
    } else '{
      if ($in.isNextToken('{')) {
        if ($in.isNextToken('}')) $default
        else {
          $in.rollbackToken()
          var x = $newBuilder
          var i = 0
          while ({
            ${readKV('x)}
            i += 1
            if (i > ${Expr(cfg.mapMaxInsertNumber)}) $in.decodeError("too many map inserts")
            $in.isNextToken(',')
          }) ()
          if ($in.isCurrentToken('}')) ${result('x)}
          else $in.objectEndOrCommaError()
        }
      } else ${genReadNullOrTokenError(default, Expr('{'.toByte), in)}
    }

  private def genReadMapAsArray[B: Type, C: Type](newBuilder: Expr[B], readKV: Quotes ?=> Expr[B] => Expr[Unit],
                                                  result: Quotes ?=> Expr[B] => Expr[C], in: Expr[JsonReader],
                                                  default: Expr[C])(using Quotes): Expr[C] =
    if (cfg.mapMaxInsertNumber == Int.MaxValue) '{
      if ($in.isNextToken('[')) {
        if ($in.isNextToken(']')) $default
        else {
          $in.rollbackToken()
          var x = $newBuilder
          while ({
            if ($in.isNextToken('[')) {
              ${readKV('x)}
              if (!$in.isNextToken(']')) $in.arrayEndError()
            } else $in.decodeError("expected '['")
            $in.isNextToken(',')
          }) ()
          if ($in.isCurrentToken(']')) ${result('x)}
          else $in.arrayEndOrCommaError()
        }
      } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
    } else '{
      if ($in.isNextToken('[')) {
        if ($in.isNextToken(']')) $default
        else {
          $in.rollbackToken()
          var x = $newBuilder
          var i = 0
          while ({
            if ($in.isNextToken('[')) {
              ${readKV('x)}
              i += 1
              if (i > ${Expr(cfg.mapMaxInsertNumber)}) $in.decodeError("too many map inserts")
              if (!$in.isNextToken(']')) $in.arrayEndError()
            } else $in.decodeError("expected '['")
            $in.isNextToken(',')
          }) ()
          if ($in.isCurrentToken(']')) ${result('x)}
          else $in.arrayEndOrCommaError()
        }
      } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
    }

  private def genReadIntMap[V: Type](tpe: TypeRepr, readKey: Expr[Int], readVal: Expr[V], in: Expr[JsonReader],
                                     default: Expr[immutable.IntMap[V]])(using Quotes): Expr[immutable.IntMap[V]] =
    val empty = withNullValueFor(tpe)('{ immutable.IntMap.empty[V] })

    def checkInsertNumber(n: Expr[Int])(using Quotes): Expr[Unit] =
      if (cfg.mapMaxInsertNumber == Int.MaxValue) '{}
      else '{ if ($n > ${Expr(cfg.mapMaxInsertNumber)}) $in.decodeError("too many map inserts") }

    withMutableArray[Long, immutable.IntMap[V]] { (ks, setKs) =>
      withMutableArray[AnyRef, immutable.IntMap[V]] { (vs, setVs) =>
      withMutableArray[Long, immutable.IntMap[V]] { (oks, setOks) =>
      withMutableArray[AnyRef, immutable.IntMap[V]] { (ovs, setOvs) =>
        if (cfg.mapAsArray) '{
          if ($in.isNextToken('[')) {
            if ($in.isNextToken(']')) $default
            else {
              $in.rollbackToken()
              var x = $empty
              var n = 0
              while ({
                if ($in.isNextToken('[')) {
                  val k = $readKey
                  val v = { if ($in.isNextToken(',')) $readVal else $in.commaError() }
                  val i = n - 16
                  if (i < 0) x = x.updated(k, v)
                  else {
                    if (i == 0) {
                      ${setKs('{ new Array[Long](16) })}
                      ${setVs('{ new Array[AnyRef](16) })}
                    } else if (i == $ks.length) {
                      ${setOks(ks)}
                      ${setKs('{ new Array[Long](i << 1) })}
                      System.arraycopy($oks, 0, $ks, 0, i)
                      ${setOvs(vs)}
                      ${setVs('{ new Array[AnyRef](i << 1) })}
                      System.arraycopy($ovs, 0, $vs, 0, i)
                    }
                    $ks(i) = (k ^ 0x80000000).toLong << 32 | i
                    $vs(i) = v.asInstanceOf[AnyRef]
                  }
                  n += 1
                  ${checkInsertNumber('n)}
                  if (!$in.isNextToken(']')) $in.arrayEndError()
                } else $in.decodeError("expected '['")
                $in.isNextToken(',')
              }) ()
              if ($in.isCurrentToken(']')) {
                if (n <= 16) x
                else x ++ ${genBuildIntMap[V](ks, vs, '{ n - 16 })}
              } else $in.arrayEndOrCommaError()
            }
          } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
        } else '{
          if ($in.isNextToken('{')) {
            if ($in.isNextToken('}')) $default
            else {
              $in.rollbackToken()
              var x = $empty
              var n = 0
              while ({
                val k = $readKey
                val v = $readVal
                val i = n - 16
                if (i < 0) x = x.updated(k, v)
                else {
                  if (i == 0) {
                    ${setKs('{ new Array[Long](16) })}
                    ${setVs('{ new Array[AnyRef](16) })}
                  } else if (i == $ks.length) {
                    ${setOks(ks)}
                    ${setKs('{ new Array[Long](i << 1) })}
                    System.arraycopy($oks, 0, $ks, 0, i)
                    ${setOvs(vs)}
                    ${setVs('{ new Array[AnyRef](i << 1) })}
                    System.arraycopy($ovs, 0, $vs, 0, i)
                  }
                  $ks(i) = (k ^ 0x80000000).toLong << 32 | i
                  $vs(i) = v.asInstanceOf[AnyRef]
                }
                n += 1
                ${checkInsertNumber('n)}
                $in.isNextToken(',')
              }) ()
              if ($in.isCurrentToken('}')) {
                if (n <= 16) x
                else x ++ ${genBuildIntMap[V](ks, vs, '{ n - 16 })}
              } else $in.objectEndOrCommaError()
            }
          } else ${genReadNullOrTokenError(default, Expr('{'.toByte), in)}
        }
      }
      }
      }
    }

  // Builds an int map from `n` keys and values in one pass without path copying of `updated` calls: each key is stored
  // in the high 32 bits of `ks` with the sign bit flipped (to get the unsigned order of `IntMap` for sorted long values)
  // and with an index of the value in `vs` stored in the low 32 bits (to keep the last value for duplicated keys)
  private def genBuildIntMap[V: Type](ks: Expr[Array[Long]], vs: Expr[Array[AnyRef]], n: Expr[Int])
                                     (using Quotes): Expr[immutable.IntMap[V]] = '{
    def build(ks: Array[Long], vs: Array[AnyRef], from: Int, to: Int): immutable.IntMap[AnyRef] = {
      val _ = $genCodec // see `addLocalMethod`
      val k1 = (ks(from) >> 32).toInt
      val kv2 = ks(to - 1)
      val d = k1 ^ (kv2 >> 32).toInt
      if (d == 0) immutable.IntMap.singleton(k1 ^ 0x80000000, vs(kv2.toInt))
      else {
        val m = Integer.highestOneBit(d)
        var lo = from + 1
        var hi = to - 1
        while (lo < hi) {
          val mid = (lo + hi) >>> 1
          if ((((ks(mid) >> 32).toInt ^ k1) & m) == 0) lo = mid + 1
          else hi = mid
        }
        build(ks, vs, from, lo) ++ build(ks, vs, lo, to) // O(1) union for maps with non-overlapping prefixes
      }
    }

    val l = $n
    var i = 1
    while (i < l && $ks(i - 1) < $ks(i)) i += 1
    if (i != l) java.util.Arrays.sort($ks.asInstanceOf[Array[Long]], 0, l) // the cast to pass separation checking of Scala 3
    build($ks, $vs, 0, l).asInstanceOf[immutable.IntMap[V]]
  }

  private def genReadLongMap[V: Type](tpe: TypeRepr, readKey: Expr[Long], readVal: Expr[V], in: Expr[JsonReader],
                                      default: Expr[immutable.LongMap[V]])(using Quotes): Expr[immutable.LongMap[V]] =
    val empty = withNullValueFor(tpe)('{ immutable.LongMap.empty[V] })

    def checkInsertNumber(n: Expr[Int])(using Quotes): Expr[Unit] =
      if (cfg.mapMaxInsertNumber == Int.MaxValue) '{}
      else '{ if ($n > ${Expr(cfg.mapMaxInsertNumber)}) $in.decodeError("too many map inserts") }

    withMutableArray[Long, immutable.LongMap[V]] { (ks, setKs) =>
      withMutableArray[AnyRef, immutable.LongMap[V]] { (vs, setVs) =>
      withMutableArray[Long, immutable.LongMap[V]] { (oks, setOks) =>
      withMutableArray[AnyRef, immutable.LongMap[V]] { (ovs, setOvs) =>
        if (cfg.mapAsArray) '{
          if ($in.isNextToken('[')) {
            if ($in.isNextToken(']')) $default
            else {
              $in.rollbackToken()
              var x = $empty
              var n = 0
              while ({
                if ($in.isNextToken('[')) {
                  val k = $readKey
                  val v = { if ($in.isNextToken(',')) $readVal else $in.commaError() }
                  val i = n - 16
                  if (i < 0) x = x.updated(k, v)
                  else {
                    if (i == 0) {
                      ${setKs('{ new Array[Long](16) })}
                      ${setVs('{ new Array[AnyRef](16) })}
                    } else if (i == $ks.length) {
                      ${setOks(ks)}
                      ${setKs('{ new Array[Long](i << 1) })}
                      System.arraycopy($oks, 0, $ks, 0, i)
                      ${setOvs(vs)}
                      ${setVs('{ new Array[AnyRef](i << 1) })}
                      System.arraycopy($ovs, 0, $vs, 0, i)
                    }
                    $ks(i) = k
                    $vs(i) = v.asInstanceOf[AnyRef]
                  }
                  n += 1
                  ${checkInsertNumber('n)}
                  if (!$in.isNextToken(']')) $in.arrayEndError()
                } else $in.decodeError("expected '['")
                $in.isNextToken(',')
              }) ()
              if ($in.isCurrentToken(']')) {
                if (n <= 16) x
                else x ++ ${genBuildLongMap[V](ks, vs, '{ n - 16 })}
              } else $in.arrayEndOrCommaError()
            }
          } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
        } else '{
          if ($in.isNextToken('{')) {
            if ($in.isNextToken('}')) $default
            else {
              $in.rollbackToken()
              var x = $empty
              var n = 0
              while ({
                val k = $readKey
                val v = $readVal
                val i = n - 16
                if (i < 0) x = x.updated(k, v)
                else {
                  if (i == 0) {
                    ${setKs('{ new Array[Long](16) })}
                    ${setVs('{ new Array[AnyRef](16) })}
                  } else if (i == $ks.length) {
                    ${setOks(ks)}
                    ${setKs('{ new Array[Long](i << 1) })}
                    System.arraycopy($oks, 0, $ks, 0, i)
                    ${setOvs(vs)}
                    ${setVs('{ new Array[AnyRef](i << 1) })}
                    System.arraycopy($ovs, 0, $vs, 0, i)
                  }
                  $ks(i) = k
                  $vs(i) = v.asInstanceOf[AnyRef]
                }
                n += 1
                ${checkInsertNumber('n)}
                $in.isNextToken(',')
              }) ()
              if ($in.isCurrentToken('}')) {
                if (n <= 16) x
                else x ++ ${genBuildLongMap[V](ks, vs, '{ n - 16 })}
              } else $in.objectEndOrCommaError()
            }
          } else ${genReadNullOrTokenError(default, Expr('{'.toByte), in)}
        }
      }
      }
      }
    }

  // Builds a long map from `n` keys and values in one pass without path copying of `updated` calls: keys are sorted in
  // the unsigned order of `LongMap` together with values using a stable sort (to keep the last value for duplicated keys)
  private def genBuildLongMap[V: Type](ks: Expr[Array[Long]], vs: Expr[Array[AnyRef]], n: Expr[Int])
                                      (using Quotes): Expr[immutable.LongMap[V]] =
    // Sorting is inlined with arrays in local mutable variables to pass separation checking of Scala 3
    withMutableArray[Long, immutable.LongMap[V]] { (ks1, setKs1) =>
      withMutableArray[AnyRef, immutable.LongMap[V]] { (vs1, setVs1) =>
        withMutableArray[Long, immutable.LongMap[V]] { (ks2, setKs2) =>
          withMutableArray[AnyRef, immutable.LongMap[V]] { (vs2, setVs2) =>
            withMutableArray[Int, immutable.LongMap[V]] { (cs, setCs) =>
              withMutableArray[Long, immutable.LongMap[V]] { (tks, setTks) =>
              withMutableArray[AnyRef, immutable.LongMap[V]] { (tvs, setTvs) =>
              '{
                def build(ks: Array[Long], vs: Array[AnyRef], from: Int, to: Int): immutable.LongMap[AnyRef] = {
                  val _ = $genCodec // see `addLocalMethod`
                  val k1 = ks(from)
                  val d = k1 ^ ks(to - 1)
                  if (d == 0) immutable.LongMap.singleton(k1, vs(to - 1))
                  else {
                    val m = java.lang.Long.highestOneBit(d)
                    var lo = from + 1
                    var hi = to - 1
                    while (lo < hi) {
                      val mid = (lo + hi) >>> 1
                      if (((ks(mid) ^ k1) & m) == 0) lo = mid + 1
                      else hi = mid
                    }
                    build(ks, vs, from, lo) ++ build(ks, vs, lo, to) // O(1) union for maps with non-overlapping prefixes
                  }
                }

                val l = $n
                var i = 1
                while (i < l && $ks(i - 1) + Long.MinValue < $ks(i) + Long.MinValue) i += 1
                if (i != l) {
                  if (l < 64) { // stable insertion sort
                    i = 1
                    while (i < l) {
                      val k = $ks(i)
                      val v = $vs(i)
                      var j = i - 1
                      while (j >= 0 && $ks(j) + Long.MinValue > k + Long.MinValue) {
                        $ks(j + 1) = $ks(j)
                        $vs(j + 1) = $vs(j)
                        j -= 1
                      }
                      $ks(j + 1) = k
                      $vs(j + 1) = v
                      i += 1
                    }
                  } else { // stable LSD radix sort with skipping of passes for bytes that are the same for all keys
                    ${setKs1(ks)}
                    ${setVs1(vs)}
                    ${setKs2('{ new Array[Long](l) })}
                    ${setVs2('{ new Array[AnyRef](l) })}
                    ${setCs('{ new Array[Int](256) })}
                    var s = 0
                    while (s < 64) {
                      java.util.Arrays.fill($cs.asInstanceOf[Array[Int]], 0) // the cast to pass separation checking of Scala 3
                      i = 0
                      while (i < l) {
                        val b = ($ks1(i) >>> s).toInt & 0xFF
                        $cs(b) = $cs(b) + 1
                        i += 1
                      }
                      if ($cs(($ks1(0) >>> s).toInt & 0xFF) != l) {
                        var sum = 0
                        var b = 0
                        while (b < 256) {
                          val c = $cs(b)
                          $cs(b) = sum
                          sum += c
                          b += 1
                        }
                        i = 0
                        while (i < l) {
                          val k = $ks1(i)
                          val b = (k >>> s).toInt & 0xFF
                          val j = $cs(b)
                          $ks2(j) = k
                          $vs2(j) = $vs1(i)
                          $cs(b) = j + 1
                          i += 1
                        }
                        ${setTks(ks1)}
                        ${setKs1(ks2)}
                        ${setKs2(tks)}
                        ${setTvs(vs1)}
                        ${setVs1(vs2)}
                        ${setVs2(tvs)}
                      }
                      s += 8
                    }
                    if ($ks1 ne $ks) {
                      System.arraycopy($ks1, 0, $ks, 0, l)
                      System.arraycopy($vs1, 0, $vs, 0, l)
                    }
                  }
                }
                build($ks, $vs, 0, l).asInstanceOf[immutable.LongMap[V]]
              }
              }
              }
            }
          }
        }
      }
    }

  @tailrec
  private def genWriteKey[T: Type](x: Expr[T], types: List[TypeRepr], out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    val tpe = types.head
    val implKeyCodec = findImplicitKeyCodec(tpe)
    if (implKeyCodec.isDefined) '{ ${implKeyCodec.get.asInstanceOf[Expr[JsonKeyCodec[T]]]}.encodeKey($x, $out) }
    else if (isOpaque(tpe)) {
      val sTpe = opaqueDealias(tpe)
      sTpe.asType match { case '[s] => genWriteKey('{ $x.asInstanceOf[s] }, sTpe :: types.tail, out) }
    } else if (isLiteralUnion(tpe)) {
      if (!isStringLiteralUnion(tpe)) genWriteLiteral(tpe, x, genWriteConstTypeKey(_, out))
      else if (isEncodingRequiredForUnion(tpe)) '{ $out.writeKey($x.asInstanceOf[String]) }
      else '{ $out.writeNonEscapedAsciiKey($x.asInstanceOf[String]) }
    } else if (isUnion(tpe)) {
      val tpe1 = unionKeyType(tpe)
      tpe1.asType match { case '[t1] => genWriteKey('{ $x.asInstanceOf[t1] }, tpe1 :: types.tail, out) }
    } else if (tpe =:= stringTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[String]]}) }
    else if (tpe =:= booleanTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Boolean]]}) }
    else if (tpe =:= byteTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Byte]]}) }
    else if (tpe =:= shortTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Short]]}) }
    else if (tpe =:= intTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Int]]}) }
    else if (tpe =:= longTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Long]]}) }
    else if (tpe =:= floatTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Float]]}) }
    else if (tpe =:= doubleTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Double]]}) }
    else if (tpe =:= charTpe) '{ $out.writeKey(${x.asInstanceOf[Expr[Char]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Boolean]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Boolean]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Byte]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Byte]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Short]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Short]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Integer]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Integer]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Long]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Long]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Float]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Float]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Double]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Double]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Character]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.lang.Character]]}) }
    else if (tpe =:= TypeRepr.of[BigInt]) '{ $out.writeKey(${x.asInstanceOf[Expr[BigInt]]}) }
    else if (tpe =:= TypeRepr.of[BigDecimal]) '{ $out.writeKey(${x.asInstanceOf[Expr[BigDecimal]]}) }
    else if (tpe =:= TypeRepr.of[java.util.UUID]) '{ $out.writeKey(${x.asInstanceOf[Expr[java.util.UUID]]}) }
    else if (tpe =:= TypeRepr.of[Duration]) '{ $out.writeKey(${x.asInstanceOf[Expr[Duration]]}) }
    else if (tpe =:= TypeRepr.of[Instant]) '{ $out.writeKey(${x.asInstanceOf[Expr[Instant]]}) }
    else if (tpe =:= TypeRepr.of[LocalDate]) '{ $out.writeKey(${x.asInstanceOf[Expr[LocalDate]]}) }
    else if (tpe =:= TypeRepr.of[LocalDateTime]) '{ $out.writeKey(${x.asInstanceOf[Expr[LocalDateTime]]}) }
    else if (tpe =:= TypeRepr.of[LocalTime]) '{ $out.writeKey(${x.asInstanceOf[Expr[LocalTime]]}) }
    else if (tpe =:= TypeRepr.of[MonthDay]) '{ $out.writeKey(${x.asInstanceOf[Expr[MonthDay]]}) }
    else if (tpe =:= TypeRepr.of[OffsetDateTime]) '{ $out.writeKey(${x.asInstanceOf[Expr[OffsetDateTime]]}) }
    else if (tpe =:= TypeRepr.of[OffsetTime]) '{ $out.writeKey(${x.asInstanceOf[Expr[OffsetTime]]}) }
    else if (tpe =:= TypeRepr.of[Period]) '{ $out.writeKey(${x.asInstanceOf[Expr[Period]]}) }
    else if (tpe =:= TypeRepr.of[Year]) '{ $out.writeKey(${x.asInstanceOf[Expr[Year]]}) }
    else if (tpe =:= TypeRepr.of[YearMonth]) '{ $out.writeKey(${x.asInstanceOf[Expr[YearMonth]]}) }
    else if (tpe =:= TypeRepr.of[ZonedDateTime]) '{ $out.writeKey(${x.asInstanceOf[Expr[ZonedDateTime]]}) }
    else if (tpe =:= TypeRepr.of[ZoneId]) '{ $out.writeKey(${x.asInstanceOf[Expr[ZoneId]]}) }
    else if (tpe =:= TypeRepr.of[ZoneOffset]) '{ $out.writeKey(${x.asInstanceOf[Expr[ZoneOffset]]}) }
    else if ({
      checkRecursionInTypes(types)
      isValueClass(tpe) && checkNestedKeyDerivation(tpe)
    }) {
      val vtpe = valueClassValueType(tpe)
      vtpe.asType match
        case '[vt] =>
          val valueExpr = Select(x.asTerm, valueClassValueSymbol(tpe)).asExpr.asInstanceOf[Expr[vt]]
          genWriteKey(valueExpr, vtpe :: types, out)
    } else if (tpe <:< TypeRepr.of[Enumeration#Value] && checkNestedKeyDerivation(tpe)) {
      val tx = x.asInstanceOf[Expr[Enumeration#Value]]
      if (cfg.useScalaEnumValueId) '{ $out.writeKey($tx.id) }
      else genWriteScala2EnumerationName(tpe, tx, genWriteConstantKey(_, out), s => '{ $out.writeKey($s) })
    } else if (isJavaEnum(tpe) && checkNestedKeyDerivation(tpe)) {
      val enumInfo = getJavaEnumInfo(tpe)
      val tx = x.asInstanceOf[Expr[java.lang.Enum[?]]]
      genWriteJavaEnumName(tpe, tx, genWriteConstantKey(_, out), {
        if (enumInfo.hasTransformed) '{ $out.encodeError("illegal enum value: " + $tx) }
        else if (enumInfo.doEncoding) '{ $out.writeKey($tx.name) }
        else '{ $out.writeNonEscapedAsciiKey($tx.name) }
      })
    } else if (isConstType(tpe)) genWriteConstTypeKey(tpe, out)
    else if (isDecimal64(tpe)) '{ $out.writeDecimal64Key(${ genDecimal64Bits(x) }) }
    else if (isTypeRef(tpe)) {
      val sTpe = typeRefDealias(tpe)
      sTpe.asType match { case '[s] => genWriteKey('{ $x.asInstanceOf[s] }, sTpe :: types.tail, out) }
    } else cannotFindKeyCodecError(tpe)

  private def genWriteConstTypeKey(tpe: TypeRepr, out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    tpe match
      case ConstantType(StringConstant(v)) => genWriteConstantKey(v, out)
      case ConstantType(BooleanConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(ByteConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(ShortConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(IntConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(LongConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(FloatConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(DoubleConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case ConstantType(CharConstant(v)) => '{ $out.writeKey(${Expr(v)}) }
      case _ => cannotFindKeyCodecError(tpe)

  private def genWriteConstantKey(name: String, out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    if (isEncodingRequired(name)) '{ $out.writeKey(${Expr(name)}) }
    else '{ $out.writeNonEscapedAsciiKey(${Expr(name)}) }

  private def genWriteConstantVal(value: String, out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    if (isEncodingRequired(value)) '{ $out.writeVal(${Expr(value)}) }
    else '{ $out.writeNonEscapedAsciiVal(${Expr(value)}) }

  private def genWriteArray[T: Type](x: Expr[Iterable[T]], writeVal: Quotes ?=> (Expr[JsonWriter], Expr[T]) => Expr[Unit],
                                     out: Expr[JsonWriter])(using Quotes): Expr[Unit] = '{
    $out.writeArrayStart()
    $x.foreach { x =>
      val _ = $genCodec // see `addLocalMethod`
      ${writeVal(out, 'x)}
    }
    $out.writeArrayEnd()
  }

  private def genWriteArray2[T: Type](x: Expr[Iterator[T]], writeVal: Quotes ?=> (Expr[JsonWriter], Expr[T]) => Expr[Unit],
                                      out: Expr[JsonWriter])(using Quotes): Expr[Unit] = '{
    $out.writeArrayStart()
    while ($x.hasNext) {
      val v = $x.next()
      ${writeVal(out, 'v)}
    }
    $out.writeArrayEnd()
  }

  private def genWriteMapScala[K: Type, V: Type](x: Expr[collection.Map[K, V]],
                                                 writeKey: Quotes ?=> (Expr[JsonWriter], Expr[K]) => Expr[Unit],
                                                 writeVal: Quotes ?=> (Expr[JsonWriter], Expr[V]) => Expr[Unit],
                                                 out: Expr[JsonWriter])(using Quotes): Expr[Unit] = '{
    $out.writeObjectStart()
    $x.foreachEntry { (k, v) =>
      val _ = $genCodec // see `addLocalMethod`
      ${writeKey(out, 'k)}
      ${writeVal(out, 'v)}
    }
    $out.writeObjectEnd()
  }

  private def genWriteMapAsArrayScala[K: Type, V: Type](x: Expr[collection.Map[K, V]],
                                                        writeKey: Quotes ?=> (Expr[JsonWriter], Expr[K]) => Expr[Unit],
                                                        writeVal: Quotes ?=> (Expr[JsonWriter], Expr[V]) => Expr[Unit],
                                                        out: Expr[JsonWriter])(using Quotes): Expr[Unit] = '{
    $out.writeArrayStart()
    $x.foreachEntry { (k, v) =>
      val _ = $genCodec // see `addLocalMethod`
      $out.writeArrayStart()
      ${writeKey(out, 'k)}
      ${writeVal(out, 'v)}
      $out.writeArrayEnd()
    }
    $out.writeArrayEnd()
  }

  private def cannotFindKeyCodecError(tpe: TypeRepr): Nothing =
    fail(s"No implicit '${TypeRepr.of[JsonKeyCodec[?]].show}' defined for '${tpe.show}'.")

  // Returns `true` if a key codec for the type can be derived, otherwise fails
  private def checkNestedKeyDerivation(tpe: TypeRepr): Boolean = cfg.deriveNestedClasses ||
    keyCodecSearchFailures.get(tpe).fold {
      fail(s"No implicit '${TypeRepr.of[JsonKeyCodec[?]].show}' defined for '${tpe.show}'. Please provide an implicitly " +
        s"accessible codec for it or turn on the '${Type.show[CodecMakerConfig]}.deriveNestedClasses' option.")
    }(cannotUseImplicitError(TypeRepr.of[JsonKeyCodec[?]], tpe, _))

  private def cannotFindValueCodecError(tpe: TypeRepr): Nothing =
    fail(if ((tpe.typeSymbol.flags.is(Flags.Abstract) || tpe.typeSymbol.flags.is(Flags.Trait)) &&
      !tpe.typeSymbol.flags.is(Flags.Final)) {
      "Only sealed traits or abstract classes are supported as an ADT base. " +
        s"Please consider sealing the '${tpe.show}' or provide a custom implicitly accessible codec for it."
    } else s"No implicit '${TypeRepr.of[JsonValueCodec[?]].show}' defined for '${tpe.show}'.")

  private def unsupportedOptValueError(tpe: TypeRepr): Nothing =
    fail(s"No implicit '${TypeRepr.of[JsonValueCodec[?]].show}' defined for '${tpe.show}'. 'Opt' supports only reference types, " +
      "'IArray', named tuples, 'Decimal64', primitive types except 'Unit', and opaque types that have any of them as an upper " +
      "bound, like 'opaque type Id <: Int = Int'.")

  // Returns `true` if a codec for the class can be derived: for the root type, recursive references to it, options,
  // and leaf classes of derived ADTs, or when `deriveNestedClasses` is turned on, otherwise fails
  private def checkNestedClassDerivation(types: List[TypeRepr], isAdtLeaf: Boolean): Boolean =
    cfg.deriveNestedClasses || isAdtLeaf || {
      val tpe = types.head
      tpe =:= types.last || tpe <:< optionOfWildcardTpe
    } || valueCodecSearchFailures.get(types.head).fold {
      fail(s"No implicit '${TypeRepr.of[JsonValueCodec[?]].show}' defined for '${types.head.show}'. Please provide an " +
        s"implicitly accessible codec for it or turn on the '${Type.show[CodecMakerConfig]}.deriveNestedClasses' option.")
    }(cannotUseImplicitError(TypeRepr.of[JsonValueCodec[?]], types.head, _))

  private def namedValueOpt(namedAnnotation: Option[Term], tpe: TypeRepr): Option[String] = namedAnnotation.map {
    case Apply(_, List(arg)) =>
      val param = arg match
        case NamedArg(_, value) => value
        case _ => arg
      param.tpe.widenTermRefByName match
        case ConstantType(StringConstant(s)) => s
        case _ => CompileTimeEval.evalExpr(param.asExpr.asInstanceOf[Expr[String]]).asTerm match
          case Literal(StringConstant(s)) => s
          case _ => fail(s"Cannot evaluate a parameter of the '@named' annotation in type '${tpe.show}': $param.")
  }

  private def namedValueOfSymbol(symbol: Symbol, tpe: TypeRepr): Option[String] =
    // Avoid loading of other annotations which can refer to classes that are missing in the classpath
    if (symbol.hasAnnotation(namedTpe.typeSymbol)) {
      val named = symbol.annotations.filter(_.tpe =:= namedTpe)
      if (named.size > 1) fail(s"Duplicated '${namedTpe.show}' defined for '${tpe.show}'.")
      namedValueOpt(named.headOption, tpe)
    } else None

  private def unexpectedFieldHandler(in: Expr[JsonReader], l: Expr[Int])(using Quotes): Expr[Unit] =
    if (cfg.skipUnexpectedFields) '{ $in.skip() }
    else '{ $in.unexpectedKeyError($l) }

  private def discriminatorValue(tpe: TypeRepr): String =
    val isEnumVal = isEnumValue(tpe)
    val symbol =
      if (isEnumVal) tpe.termSymbol
      else tpe.typeSymbol
    namedValueOfSymbol(symbol, tpe).getOrElse {
      cfg.adtLeafClassNameMapper(fullClassName(symbol)).getOrElse(fail(s"Discriminator is not defined for ${tpe.show}"))
    }

  // Full names of classes and objects that are passed to `adtLeafClassNameMapper`, e.g. `pkg.Outer.Inner`. They are
  // built like in Scala 2: without `$` suffixes of objects and names of non-class owners (e.g. methods for local classes)
  private def fullClassName(symbol: Symbol): String =
    var owner = symbol.owner
    while (!owner.isClassDef && !owner.isPackageDef) owner = owner.owner
    var name = symbol.name
    if (symbol.isClassDef && symbol.flags.is(Flags.Module) && name.endsWith("$")) name = name.substring(0, name.length - 1)
    if (owner.isPackageDef) {
      val packageName = owner.fullName
      if (packageName == "<root>" || packageName == "<empty>") name
      else s"$packageName.$name"
    } else s"${fullClassName(owner)}.$name"

  private def checkFieldNameCollisions(tpe: TypeRepr, names: Seq[String]): Unit =
    val collisions = duplicated(names)
    if (collisions.nonEmpty) {
      val formattedCollisions = collisions.mkString("'", "', '", "'")
      fail(s"Duplicated JSON key(s) defined for '${tpe.show}': $formattedCollisions. Keys are derived from " +
        s"field names of the class that are mapped by the '${TypeRepr.of[CodecMakerConfig].show}.fieldNameMapper' " +
        s"function or can be overridden by '${TypeRepr.of[named].show}' annotation(s). Result keys should be " +
        s"unique and should not match with a key for the discriminator field that is specified by the " +
        s"'${TypeRepr.of[CodecMakerConfig].show}.discriminatorFieldName' option.")
    }

  private def checkDiscriminatorValueCollisions(tpe: TypeRepr, names: Seq[String]): Unit =
    val collisions = duplicated(names)
    if (collisions.nonEmpty) {
      val formattedCollisions = collisions.mkString("'", "', '", "'")
      fail(s"Duplicated discriminator defined for ADT base '${tpe.show}': $formattedCollisions. Values for " +
        s"leaf classes of ADT that are returned by the '${Type.show[CodecMakerConfig]}.adtLeafClassNameMapper' " +
        s"function should be unique. Names: $names")
    }

  private def withNullValueFor[T: Type](tpe: TypeRepr)(f: => Expr[T]): Expr[T] =
    val refKey = new NullValueKey(tpe)
    refs.getOrElse(refKey, {
      val value = f.asTerm // can add other values
      val ref = addField(s"c${refs.size}", tpe, value)
      refs.update(refKey, ref)
      ref
    }).asExpr.asInstanceOf[Expr[T]]

  // Empty values of immutable collections are shared, others are created for each usage
  private def withImmutableNullValueFor[T: Type](tpe: TypeRepr)(f: => Expr[T]): Expr[T] =
    if (tpe <:< TypeRepr.of[immutable.Iterable[?]]) withNullValueFor(tpe)(f)
    else f

  private def withEqualsFor[T: Type](refKey: EqualsMethodKey, arg1: Expr[T], arg2: Expr[T])
                                    (f: (Expr[T], Expr[T]) => Expr[Boolean]): Expr[Boolean] =
    Apply(refs.getOrElse(refKey, {
      val sym = Symbol.newMethod(localDefsOwner, s"q${refs.size}",
        MethodType("x1" :: "x2" :: Nil)(_ => refKey.tpe :: refKey.tpe :: Nil, _ => booleanTpe))
      val ref = Ref(sym)
      refs.update(refKey, ref)
      addLocalMethod(sym) { params =>
        val List(x1, x2) = params
        f(x1.asExpr.asInstanceOf[Expr[T]], x2.asExpr.asInstanceOf[Expr[T]]).asTerm
      }
      ref
    }), List(arg1.asTerm, arg2.asTerm)).asExpr.asInstanceOf[Expr[Boolean]]

  private def genArrayEquals[T: Type](tpe: TypeRepr, x1t: Expr[T], x2t: Expr[T])(using Quotes): Expr[Boolean] =
    val tpe1 = typeArg1(tpe)
    val nonNullTpe1 = nonNullArrayType(tpe1)
    if (nonNullTpe1.isDefined) {
      val tpe2 = tpe match
        case AppliedType(tycon, _) => tycon.appliedTo(nonNullTpe1.get)
      tpe2.asType match
        case '[t2] => genArrayEquals[t2](tpe2, '{ $x1t.asInstanceOf[t2] }, '{ $x2t.asInstanceOf[t2] })
    } else if (tpe1 <:< arrayOfWildcardTpe) {
      tpe1.asType match
        case '[t1] =>
          val x1 = x1t.asInstanceOf[Expr[Array[t1]]]
          val x2 = x2t.asInstanceOf[Expr[Array[t1]]]

          def arrEquals(i: Expr[Int])(using Quotes): Expr[Boolean] =
            withEqualsFor(new EqualsMethodKey(tpe1), '{ $x1($i) }, '{ $x2($i) })((x1, x2) => genArrayEquals(tpe1, x1, x2))

          '{
            ($x1 eq $x2) || (($x1 != null) && ($x2 != null) && {
              val l = $x1.length
              ($x2.length == l) && {
                var i = 0
                while (i < l && ${arrEquals('i)}) i += 1
                i == l
              }
            })
          }
    } else if (isIArray(tpe1)) {
      tpe1.asType match
        case '[t1] =>
          val x1 = x1t.asInstanceOf[Expr[IArray[t1]]]
          val x2 = x2t.asInstanceOf[Expr[IArray[t1]]]

          def arrEquals(i: Expr[Int])(using Quotes): Expr[Boolean] =
            withEqualsFor(new EqualsMethodKey(tpe1), '{ $x1($i) }, '{ $x2($i) })((x1, x2) => genArrayEquals(tpe1, x1, x2))

          '{
            ($x1 eq $x2.asInstanceOf[AnyRef]) || (($x1.asInstanceOf[AnyRef] != null) && ($x2.asInstanceOf[AnyRef] != null) && {
              val l = $x1.length
              ($x2.length == l) && {
                var i = 0
                while (i < l && ${arrEquals('i)}) i += 1
                i == l
              }
            })
          }
    } else if (isIArray(tpe)) {
      if (tpe1 =:= anyRefTpe) {
        '{ IArray.equals(${x1t.asInstanceOf[Expr[IArray[AnyRef]]]}, ${x2t.asInstanceOf[Expr[IArray[AnyRef]]]}) }
      } else {
        tpe1.asType match
          case '[t1] =>
            val x1 = x1t.asInstanceOf[Expr[IArray[t1]]]
            val x2 = x2t.asInstanceOf[Expr[IArray[t1]]]

            '{
              ($x1 eq $x2.asInstanceOf[AnyRef]) || (($x1.asInstanceOf[AnyRef] != null) && ($x2.asInstanceOf[AnyRef] != null) && {
                val l = $x1.length
                ($x2.length == l) && {
                  var i = 0
                  while (i < l && ${
                    if (isStoredAsPrimitive(tpe1)) '{ $x1.asInstanceOf[Array[t1]](i) == $x2.asInstanceOf[Array[t1]](i) }
                    else '{ $x1(i) == $x2(i) }
                  }) i += 1
                  i == l
                }
              })
            }
      }
    } else if (tpe1 =:= booleanTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Boolean]]]}, ${x2t.asInstanceOf[Expr[Array[Boolean]]]}) }
    } else if (tpe1 =:= byteTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Byte]]]}, ${x2t.asInstanceOf[Expr[Array[Byte]]]}) }
    } else if (tpe1 =:= shortTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Short]]]}, ${x2t.asInstanceOf[Expr[Array[Short]]]}) }
    } else if (tpe1 =:= intTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Int]]]}, ${x2t.asInstanceOf[Expr[Array[Int]]]}) }
    } else if (tpe1 =:= longTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Long]]]}, ${x2t.asInstanceOf[Expr[Array[Long]]]}) }
    } else if (isDecimal64(tpe1) || optValueType(tpe1).exists(isDecimal64OrSubtype)) {
      '{
        java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[?]]]}.asInstanceOf[Array[Long]],
          ${x2t.asInstanceOf[Expr[Array[?]]]}.asInstanceOf[Array[Long]])
      }
    } else if (optValueType(tpe1).isDefined) {
      optValueType(tpe1).get.asType match
        case '[t1] =>
          val x1 = x1t.asInstanceOf[Expr[Array[Opt[t1]]]]
          val x2 = x2t.asInstanceOf[Expr[Array[Opt[t1]]]]
          '{
            ($x1 eq $x2) || (($x1 != null) && ($x2 != null) && {
              val l = $x1.length
              ($x2.length == l) && {
                var i = 0
                while (i < l && $x1(i) === $x2(i)) i += 1
                i == l
              }
            })
          }
    } else if (tpe1 =:= floatTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Float]]]}, ${x2t.asInstanceOf[Expr[Array[Float]]]}) }
    } else if (tpe1 =:= doubleTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Double]]]}, ${x2t.asInstanceOf[Expr[Array[Double]]]}) }
    } else if (tpe1 =:= charTpe) {
      '{ java.util.Arrays.equals(${x1t.asInstanceOf[Expr[Array[Char]]]}, ${x2t.asInstanceOf[Expr[Array[Char]]]}) }
    } else if (tpe1 <:< anyRefTpe || isNullable(tpe1) || isValueClass(tpe1)) { // arrays store value classes as objects
      '{ java.util.Arrays.equals($x1t.asInstanceOf[Array[AnyRef | Null]], $x2t.asInstanceOf[Array[AnyRef | Null]]) }
    } else {
      val tpe2 = // arrays of these types have the same representation as arrays of their underlying or widened types
        if (isOpaque(tpe1)) opaqueDealias(tpe1)
        else if (isConstType(tpe1) || isLiteralUnion(tpe1)) unionTypes(tpe1).head.widen.dealias
        else fail(s"Can't compare arrays of type ${tpe1.show}")
      val arrayTpe = defn.ArrayClass.typeRef.appliedTo(tpe2)
      arrayTpe.asType match
        case '[t2] => genArrayEquals[t2](arrayTpe, '{ $x1t.asInstanceOf[t2] }, '{ $x2t.asInstanceOf[t2] })
    }

  private def withDecoderFor[T: Type](refKey: DecoderMethodKey, arg: Expr[T], in: Expr[JsonReader])
                                     (f: (Expr[JsonReader], Expr[T]) => Expr[T]): Expr[T] =
    withDecoderMethodFor(refKey, arg, in)((in, default, _) => f(in, default))

  private def withDecoderMethodFor[T: Type](refKey: DecoderMethodKey, arg: Expr[T], in: Expr[JsonReader])
                                           (f: (Expr[JsonReader], Expr[T], Symbol) => Expr[T]): Expr[T] =
    Apply(refs.getOrElse(refKey, {
      val sym = Symbol.newMethod(localDefsOwner, s"d${refs.size}",
        MethodType("in" :: "default" :: Nil)(_ => jsonReaderTpe :: refKey.tpe :: Nil, _ => refKey.tpe))
      val ref = Ref(sym)
      refs.update(refKey, ref)
      addLocalMethod(sym) { params =>
        val List(in, default) = params
        f(in.asExpr.asInstanceOf[Expr[JsonReader]], default.asExpr.asInstanceOf[Expr[T]], sym).asTerm
      }
      ref
    }), in.asTerm :: arg.asTerm :: Nil).asExpr.asInstanceOf[Expr[T]]

  private def withEncoderFor[T: Type](refKey: EncoderMethodKey, arg: Expr[T], out: Expr[JsonWriter])
                                     (f: (Expr[JsonWriter], Expr[T]) => Expr[Unit]): Expr[Unit] =
    Apply(refs.getOrElse(refKey, {
      val sym = Symbol.newMethod(localDefsOwner, s"e${refs.size}",
        MethodType("x" :: "out" :: Nil)(_ => refKey.tpe :: jsonWriterTpe :: Nil, _ => unitTpe))
      val ref = Ref(sym)
      refs.update(refKey, ref)
      addLocalMethod(sym) { params =>
        val List(x, out) = params
        f(out.asExpr.asInstanceOf[Expr[JsonWriter]], x.asExpr.asInstanceOf[Expr[T]]).asTerm
      }
      ref
    }), List(arg.asTerm, out.asTerm)).asExpr.asInstanceOf[Expr[Unit]]

  // Returns `true` for types of fields of classes, tuples, and named tuples with more than 64 fields
  private def isFieldOfWideType(types: List[TypeRepr]): Boolean = types.tail match
    case tpe :: _ => typeInfos.get(tpe) match
      case Some(typeInfo: ParametrizedTypeInfo) => typeInfo.fields.size > 64
      case _ => isTuple(tpe) && (if (isGenericTuple(tpe)) genericTupleTypeArgs(tpe) else typeArgs(tpe)).size > 64
    case _ => false

  // Code for options, `Opt`, and unions with `null` is inlined, except for fields of wide types, where own methods keep decoding and
  // encoding of all fields small. Keys differ from ones for nested options that are parsed and serialized as ADTs
  private def withOptionalDecoderFor[T: Type](types: List[TypeRepr], isStringified: Boolean, default: Expr[T], in: Expr[JsonReader])
                                             (f: (Expr[JsonReader], Expr[T]) => Expr[T]): Expr[T] =
    if (isFieldOfWideType(types)) withDecoderFor(new DecoderMethodKey(types.head, isStringified, false, true), default, in)(f)
    else f(in, default)

  private def withOptionalEncoderFor[T: Type](types: List[TypeRepr], isStringified: Boolean, m: Expr[T], out: Expr[JsonWriter])
                                             (f: (Expr[JsonWriter], Expr[T]) => Expr[Unit]): Expr[Unit] =
    if (isFieldOfWideType(types)) withEncoderFor(new EncoderMethodKey(types.head, isStringified, None, true), m, out)(f)
    else f(out, m)

  // Bits of `Decimal64` values are compared, as for fields of the `Decimal64` type, so `NaN` values are equal
  private def genOptNotEquals[A: Type](types: List[TypeRepr], x: Expr[Opt[A]], d: Expr[Opt[A]])(using Quotes): Expr[Boolean] =
    if (isDecimal64OrSubtype(TypeRepr.of[A])) '{ $x.asInstanceOf[Long] != $d.asInstanceOf[Long] }
    else if (isFieldOfWideType(types)) '{ !${withEqualsFor(new EqualsMethodKey(TypeRepr.of[Opt[A]]), x, d)((x1, x2) => '{ $x1 === $x2 })} }
    else '{ $x =!= $d }

  private def genNullValue[T: Type](types: List[TypeRepr], isAdtLeaf: Boolean = false)(using Quotes): Expr[T] = {
    val tpe = types.head
    val implValueCodec = findImplicitValueCodec(tpe, isAdtLeaf)
    if (implValueCodec.isDefined) '{ ${implValueCodec.get}.nullValue }
    else if (nonNullType(tpe).isDefined) '{ null.asInstanceOf[T] }
    else if (isOpt(tpe)) {
      val tpe1 = typeArg1(tpe)
      if (!isSupportedByOpt(tpe1)) unsupportedOptValueError(tpe)
      tpe1.asType match { case '[t1] => '{ Opt.empty[t1].asInstanceOf[T] } }
    } else if (isOpaque(tpe)) {
      val sTpe = opaqueDealias(tpe)
      sTpe.asType match { case '[st] => '{ ${genNullValue[st](sTpe :: types.tail)}.asInstanceOf[T] } }
    } else if (isLiteralUnion(tpe)) {
      if (isStringLiteralUnion(tpe)) '{ null.asInstanceOf[T] }
      else genNullValue[T](unionTypes(tpe).head :: types.tail)
    } else if (isUnion(tpe)) {
      val tpe1 = unionValueType(tpe)
      tpe1.asType match { case '[t1] => '{ ${genNullValue[t1](tpe1 :: types.tail)}.asInstanceOf[T] } }
    } else if (tpe =:= stringTpe) '{ null.asInstanceOf[String] }
    else if (tpe =:= booleanTpe) Literal(BooleanConstant(false)).asExpr
    else if (tpe =:= byteTpe) Literal(ByteConstant(0)).asExpr
    else if (tpe =:= shortTpe) Literal(ShortConstant(0)).asExpr
    else if (tpe =:= intTpe) Literal(IntConstant(0)).asExpr
    else if (tpe =:= longTpe) Literal(LongConstant(0)).asExpr
    else if (tpe =:= floatTpe) Literal(FloatConstant(0f)).asExpr
    else if (tpe =:= doubleTpe) Literal(DoubleConstant(0d)).asExpr
    else if (tpe =:= charTpe) Literal(CharConstant('\u0000')).asExpr
    else if (tpe =:= TypeRepr.of[java.lang.Boolean]) '{ java.lang.Boolean.valueOf(false) }
    else if (tpe =:= TypeRepr.of[java.lang.Byte]) '{ java.lang.Byte.valueOf(0: Byte) }
    else if (tpe =:= TypeRepr.of[java.lang.Short]) '{ java.lang.Short.valueOf(0: Short) }
    else if (tpe =:= TypeRepr.of[java.lang.Integer]) '{ java.lang.Integer.valueOf(0) }
    else if (tpe =:= TypeRepr.of[java.lang.Long]) '{ java.lang.Long.valueOf(0L) }
    else if (tpe =:= TypeRepr.of[java.lang.Float]) '{ java.lang.Float.valueOf(0f) }
    else if (tpe =:= TypeRepr.of[java.lang.Double]) '{ java.lang.Double.valueOf(0d) }
    else if (tpe =:= TypeRepr.of[java.lang.Character]) '{ java.lang.Character.valueOf('\u0000') }
    else if ({
      checkRecursionInTypes(types)
      isOption(tpe, types.tail)
    }) Ref(defn.NoneModule).asExpr
    else if (isValueClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
      val tpe1 = valueClassValueType(tpe)
      tpe1.asType match { case'[t1] => genNewValueClass(tpe, genNullValue[t1](tpe1 :: types).asTerm).asExpr }
    } else if (isCollection(tpe)) {
      if (tpe <:< arrayOfWildcardTpe) withNullValueFor(tpe) {
        typeArg1(tpe).asType match { case '[t1] => genNewArray[t1](Expr(0)) }
      } else if (isIArray(tpe)) withNullValueFor(tpe) {
        typeArg1(tpe).asType match { case '[t1] => '{ ${genNewArray[t1](Expr(0))}.asInstanceOf[IArray[t1]] } }
      } else if (tpe <:< TypeRepr.of[mutable.BitSet]) '{ new mutable.BitSet }
      else if (tpe <:< TypeRepr.of[collection.BitSet]) withNullValueFor(tpe)('{ immutable.BitSet.empty })
      else if (isNonEmptyList(tpe)) '{ null.asInstanceOf[T] }
      else if (tpe <:< TypeRepr.of[List[?]] || tpe.typeSymbol == TypeRepr.of[Seq[?]].typeSymbol) '{ Nil }
      else if (tpe <:< TypeRepr.of[collection.SortedSet[?]] || tpe <:< TypeRepr.of[mutable.PriorityQueue[?]]) {
        // Orderings are resolved per usage, because they can be not initialized yet when codecs are created
        val tpe1 = typeArg1(tpe)
        Apply(scalaCollectionEmpty(tpe, tpe1), List(summonOrdering(tpe1))).asExpr
      } else if (tpe <:< TypeRepr.of[mutable.ArraySeq[?]] || tpe <:< TypeRepr.of[immutable.ArraySeq[?]] ||
          tpe <:< TypeRepr.of[mutable.UnrolledBuffer[?]]) {
        withImmutableNullValueFor(tpe) {
          val tpe1 = typeArg1(tpe)
          Apply(scalaCollectionEmpty(tpe, tpe1), List(summonClassTag(tpe1))).asExpr
        }
      } else if (tpe <:< TypeRepr.of[immutable.IntMap[?]] || tpe <:< TypeRepr.of[immutable.LongMap[?]] ||
          tpe <:< TypeRepr.of[immutable.Seq[?]] || tpe <:< TypeRepr.of[immutable.Set[?]]) withNullValueFor(tpe) {
        scalaCollectionEmpty(tpe, typeArg1(tpe)).asExpr
      } else if (tpe <:< TypeRepr.of[mutable.LongMap[?]]) scalaCollectionEmpty(tpe, typeArg1(tpe)).asExpr
      else if (tpe <:< TypeRepr.of[collection.SortedMap[?, ?]] || tpe <:< TypeRepr.of[mutable.CollisionProofHashMap[?, ?]]) {
        val tpe1 = typeArg1(tpe)
        Apply(scalaMapEmpty(tpe, tpe1, typeArg2(tpe)), List(summonOrdering(tpe1))).asExpr
      } else if (tpe <:< TypeRepr.of[immutable.TreeSeqMap[?, ?]]) withNullValueFor(tpe) {
        typeArg1(tpe).asType match { case '[t1] =>
          typeArg2(tpe).asType match { case '[t2] => '{ immutable.TreeSeqMap.empty[t1, t2] } }
        }
      } else if (tpe <:< TypeRepr.of[immutable.Map[?, ?]]) withNullValueFor(tpe) {
        scalaMapEmpty(tpe, typeArg1(tpe), typeArg2(tpe)).asExpr
      } else if (tpe <:< TypeRepr.of[collection.Map[?, ?]]) {
        scalaMapEmpty(tpe, typeArg1(tpe), typeArg2(tpe)).asExpr
      } else if (tpe <:< iterableOfWildcardTpe || tpe <:< iteratorOfWildcardTpe) {
        scalaCollectionEmpty(tpe, typeArg1(tpe)).asExpr
      } else '{ null.asInstanceOf[T] }
    } else if (isEnumOrModuleValue(tpe)) enumOrModuleValueRef(tpe).asExpr
    else if (nullTpe <:< tpe) Literal(NullConstant()).asExpr
    else if (isDecimal64(tpe)) '{ 0x31C0000000000000L.asInstanceOf[T] } // zero with the zero scale
    else if (isTypeRef(tpe)) {
      val sTpe = typeRefDealias(tpe)
      sTpe.asType match { case '[st] => '{ ${genNullValue[st](sTpe :: types.tail)}.asInstanceOf[T] } }
    } else if (isConstType(tpe)) tpe match { case ConstantType(c) => Literal(c).asExpr }
    else '{ null.asInstanceOf[T] }
  }.asInstanceOf[Expr[T]]

  private def genReadSealedClass[T: Type](types: List[TypeRepr], in: Expr[JsonReader], default: Expr[T],
                                          isStringified: Boolean, method: Symbol)(using Quotes): Expr[T] = {
    val tpe = types.head
    val leafClasses = adtLeafClasses(tpe)
    val currentDiscriminator = cfg.discriminatorFieldName
    val discriminatorError =
      cfg.discriminatorFieldName.fold('{ $in.discriminatorError() })(n => '{ $in.discriminatorValueError(${Expr(n)}) })
    checkDiscriminatorValueCollisions(tpe, leafClasses.map(discriminatorValue))

    def genReadLeafClass[T: Type](subTpe: TypeRepr)(using Quotes): Expr[T] =
      val useDiscriminator = cfg.discriminatorFieldName.isDefined
      if (subTpe =:= tpe) genReadNonAbstractScalaClass(getClassInfo(tpe), types, useDiscriminator, in, genNullValue[T](types))
      else {
        val allTypes = subTpe :: types
        genReadVal(allTypes, genNullValue[T](allTypes, isAdtLeaf = true), isStringified, useDiscriminator, in, isAdtLeaf = true)
      }

    def genReadSubclass[st: Type](subTpe: TypeRepr)(using Quotes): Expr[st] =
      if (currentDiscriminator.isDefined) '{
        $in.rollbackToMark()
        ${genReadLeafClass[st](subTpe)}
      } else if (!cfg.circeLikeObjectEncoding && isEnumOrModuleValue(subTpe)) enumOrModuleValueRef(subTpe).asExpr.asInstanceOf[Expr[st]]
      else genReadLeafClass[st](subTpe)

    def genReadCollisions(subTpes: collection.Seq[TypeRepr], l: Expr[Int])(using Quotes): Expr[T] =
      subTpes.foldRight(discriminatorError.asInstanceOf[Expr[T]]) { (subTpe, acc) =>
        subTpe.asType match
          case '[st] => '{
            if ($in.isCharBufEqualsTo($l, ${Expr(discriminatorValue(subTpe))})) ${genReadSubclass[st](subTpe)}
            else $acc
          }.asInstanceOf[Expr[T]]
      }

    def genReadCollisionsWithReturn(subTpes: collection.Seq[TypeRepr], l: Expr[Int])(using Quotes): Expr[Unit] =
      subTpes.map { subTpe =>
        subTpe.asType match
          case '[st] => '{
            if ($in.isCharBufEqualsTo($l, ${Expr(discriminatorValue(subTpe))})) ${
              Return(genReadSubclass[st](subTpe).asTerm, method).asExpr
            }
          }.asInstanceOf[Expr[Unit]]
      }.reduceLeft((acc, x) => '{ $acc; $x })

    // When `useReturn` is `true` successfully parsed values are returned from the enclosing decoding method, so the
    // discriminator error is thrown only once after the switch
    def genReadSubclassesBlock(leafClasses: collection.Seq[TypeRepr], l: Expr[Int], useReturn: Boolean)(using Quotes): Expr[T] =
      if (leafClasses.size <= 8 && leafClasses.foldLeft(0)(_ + discriminatorValue(_).length) <= 64) {
        genReadCollisions(leafClasses, l)
      } else {
        val hashCode = (t: TypeRepr) => {
          val cs = discriminatorValue(t).toCharArray
          JsonReader.toHashCode(cs, cs.length)
        }
        val scrutinee = '{ $in.charBufToHashCode($l): @scala.annotation.switch }.asTerm
        val cases = groupByOrdered(leafClasses)(hashCode).map { case (hash, ts) =>
          val checkNameAndReadValue = if (useReturn) genReadCollisionsWithReturn(ts, l) else genReadCollisions(ts, l)
          CaseDef(Literal(IntConstant(hash)), None, checkNameAndReadValue.asTerm)
        }
        if (useReturn) {
          val lastCase = CaseDef(Wildcard(), None, '{ () }.asTerm)
          val switch = Match(scrutinee, (cases :+ lastCase).toList).asExpr.asInstanceOf[Expr[Unit]]
          '{
            $switch
            $discriminatorError
          }.asInstanceOf[Expr[T]]
        } else {
          val lastCase = CaseDef(Wildcard(), None, discriminatorError.asTerm)
          Match(scrutinee, (cases :+ lastCase).toList).asExpr.asInstanceOf[Expr[T]]
        }
      }

    def genReadJsObjClass(objClasses: Seq[TypeRepr], useCurrentToken: Boolean)(using Quotes): Expr[T] = {
      def checkToken: Expr[Boolean] =
        if (useCurrentToken) '{ $in.isCurrentToken('{') }
        else '{ $in.isNextToken('{') }

      def setMark: Expr[Unit] =
        if (useCurrentToken) '{
          $in.rollbackToken()
          $in.setMark()
        } else '{ $in.setMark() }

      currentDiscriminator match
        case None => '{
          if (${checkToken}) {
            val l = $in.readKeyAsCharBuf()
            val r = ${genReadSubclassesBlock(objClasses, 'l, false)}
            if ($in.isNextToken('}')) r
            else $in.objectEndOrCommaError()
          } else $in.readNullOrError($default, {
            if ($default == null) "expected '\"' or '{'"
            else "expected '\"' or '{' or null"
          })
        }
        case Some(discrFieldName) =>
          if (cfg.requireDiscriminatorFirst) '{
            ${setMark}
            if ($in.isNextToken('{')) {
              if (${genIsExpectedKey(in, discrFieldName)}) {
                val l = $in.readStringAsCharBuf()
                ${genReadSubclassesBlock(objClasses, 'l, true)}
              } else $in.decodeError(${Expr("expected key: \"" + discrFieldName + '"')})
            } else {
              $in.resetMark()
              $in.readNullOrTokenError($default, '{')
            }
          } else '{
            ${setMark}
            if ($in.isNextToken('{')) {
              if ($in.skipToKey(${Expr(discrFieldName)})) {
                val l = $in.readStringAsCharBuf()
                ${genReadSubclassesBlock(objClasses, 'l, true)}
              } else $in.requiredFieldError(${Expr(discrFieldName)})
            } else {
              $in.resetMark()
              $in.readNullOrTokenError($default, '{')
            }
          }
    }

    if (currentDiscriminator eq None) {
      val (leafModuleClasses, leafCaseClasses) =
        leafClasses.partition(x => !cfg.circeLikeObjectEncoding && isEnumOrModuleValue(x))
      if (leafModuleClasses.nonEmpty && leafCaseClasses.nonEmpty) {
        '{
          if ($in.isNextToken('"')) {
            $in.rollbackToken()
            val l = $in.readStringAsCharBuf()
            ${genReadSubclassesBlock(leafModuleClasses, 'l, true)}
          } else ${genReadJsObjClass(leafCaseClasses, true)}
        }.asInstanceOf[Expr[T]]
      } else if (leafCaseClasses.nonEmpty) genReadJsObjClass(leafCaseClasses, false)
      else '{
        if ($in.isNextToken('"')) {
          $in.rollbackToken()
          val l = $in.readStringAsCharBuf()
          ${genReadSubclassesBlock(leafModuleClasses, 'l, true)}
        } else $in.readNullOrTokenError($default, '"')
      }.asInstanceOf[Expr[T]]
    } else genReadJsObjClass(leafClasses, false)
  }

  private def genReadNonAbstractScalaClass[T: Type](typeInfo: ParametrizedTypeInfo, types: List[TypeRepr], useDiscriminator: Boolean,
                                                    in: Expr[JsonReader], default: Expr[T])(using Quotes): Expr[T] = {
    val tpe = types.head
    val fields = typeInfo.fields
    val mappedNames = fields.map(_.mappedName)
    val readFieldNames =
      if (useDiscriminator) cfg.discriminatorFieldName.fold(mappedNames)(mappedNames :+ _)
      else mappedNames
    checkFieldNameCollisions(tpe, readFieldNames)
    val isMatchedByBytes = readFieldNames.nonEmpty && readFieldNames.forall(!isEncodingRequired(_)) // keys that are written by bytes as is
    val isShortObject = readFieldNames.nonEmpty && readFieldNames.size <= 8 && readFieldNames.foldLeft(0)(_ + _.length) <= 64
    val nsSym = symbol("ns", TypeRepr.of[Array[String]])
    val ns = Ref(nsSym).asExpr.asInstanceOf[Expr[Array[String]]]
    // Fields of non-empty lists are always required because they have no empty value to use for missing fields
    val required = fields.foldLeft(Set.newBuilder[String]) { (acc, fieldInfo) =>
      if (!((!cfg.requireDefaultFields && fieldInfo.symbol.flags.is(Flags.HasDefault)) ||
        isOption(fieldInfo.resolvedTpe, types) || isNullable(opaqueDealias(fieldInfo.resolvedTpe)) || isOptOrSubtype(fieldInfo.resolvedTpe) ||
        (!cfg.requireCollectionFields && isCollection(fieldInfo.resolvedTpe) &&
          !isNonEmptyList(fieldInfo.resolvedTpe)))) {
        acc.addOne(fieldInfo.mappedName)
      }
      acc
    }.result()
    val withDependentDefaultValues = typeInfo.withDependentDefaultValues
    // Dependent default values use values of other fields, so they are set after parsing. A field of a reference type
    // starts with the empty value of its type (`null`, `None`, or an empty collection), or with a non-empty list that
    // its decoder returns for `[]` like a default value. If the field still holds that value after parsing, it was
    // missing, `null`, or empty, and it gets its default value like other fields with defaults. Fields of other types,
    // fields of inlined one value classes that decode JSON `null` by their values, fields of unions with `Null`, and
    // fields with implicit codecs that can return their empty values for present values, use presence flags instead
    val nullValuesOfDependentDefaultsBuilder = Set.newBuilder[String]
    val nullChecksOfDependentDefaultsBuilder = Set.newBuilder[String]
    fields.foreach { fieldInfo =>
      val mappedName = fieldInfo.mappedName
      val fTpe = fieldInfo.resolvedTpe
      if (withDependentDefaultValues.contains(mappedName) && fTpe <:< TypeRepr.of[AnyRef] && !isConstType(fTpe) &&
        !isBoxedPrimitive(fTpe) && !isValueClass(fTpe) && !isNullable(opaqueDealias(fTpe)) && findImplicitValueCodec(fTpe).isEmpty &&
        (cfg.useDefaultForNullOrEmpty || !isOption(fTpe, types) && !isCollection(fTpe))) {
        nullValuesOfDependentDefaultsBuilder += mappedName
        // Decoders reject JSON `null` when the empty value is `null`, so it is checked before decoding
        if (!isOption(fTpe, types) && !isCollection(fTpe)) nullChecksOfDependentDefaultsBuilder += mappedName
      }
    }
    val withNullValuesOfDependentDefaults = nullValuesOfDependentDefaultsBuilder.result()
    val withNullChecksOfDependentDefaults = nullChecksOfDependentDefaultsBuilder.result()
    val paramVarNum = fields.size
    val lastParamVarIndex = Math.max(0, (paramVarNum - 1) >> 5)
    val lastParamVarBits = -1 >>> -paramVarNum
    val paramVars =
      if (paramVarNum == 0 || required.isEmpty && !cfg.checkFieldDuplication && withDependentDefaultValues.isEmpty) Nil
      else (0 to lastParamVarIndex).foldLeft(new mutable.ArrayBuffer[ValDef]) { (acc, i) =>
        acc.addOne(ValDef(symbol(s"p$i", intTpe, Flags.Mutable), new Some(Literal(IntConstant {
          if (i == lastParamVarIndex) lastParamVarBits
          else -1
        }))))
      }
    val checkReqVars =
      if (required.isEmpty) Nil
      else paramVars.map {
        val reqMasks = fields.grouped(32).toArray.map(_.foldLeft(0) {
          var i = -1
          (acc, fieldInfo) =>
            i += 1
            if (required.contains(fieldInfo.mappedName)) acc | 1 << i
            else acc
        })
        var i = -1
        nValDef =>
          i += 1
          val n = Ref(nValDef.symbol).asExpr.asInstanceOf[Expr[Int]]
          val reqMask = reqMasks(i)
          val offset = i << 5
          (if (reqMask == -1 || (i == lastParamVarIndex && reqMask == lastParamVarBits)) {
            '{ if ($n != 0) $in.requiredFieldError(${genFieldName(ns, offset, '{ java.lang.Integer.numberOfTrailingZeros($n) })}) }
          } else {
            val m = Expr(reqMask)
            '{
              if (($n & $m) != 0) $in.requiredFieldError(${genFieldName(ns, offset, '{ java.lang.Integer.numberOfTrailingZeros($n & $m) })})
            }
          }).asTerm
      }
    val readVars = new mutable.ArrayBuffer[ValDef](paramVarNum)
    val readVarsMap = new mutable.HashMap[String, ValDef](paramVarNum << 1, 0.5)
    // Read variables of reference types start from local values that are also passed to decoders as defaults, so a
    // repeated key is parsed like the first one, and the last key wins. Local values are defined right before their
    // read variables to evaluate default values in the order of fields
    val initValDefs = new mutable.HashMap[String, ValDef]
    val readVarStats = new mutable.ListBuffer[Statement]
    fields.foreach { fieldInfo =>
      val fTpe = fieldInfo.resolvedTpe
      fTpe.asType match
        case '[ft] =>
          val mappedName = fieldInfo.mappedName
          val sym = symbol(s"_$mappedName", fTpe, Flags.Mutable)
          val initVal =
            if (withNullValuesOfDependentDefaults.contains(mappedName) && isNonEmptyList(fTpe)) {
              typeArg1(fTpe).asType match { case '[t1] => '{ new ::[t1](null.asInstanceOf[t1], Nil) }.asTerm }
            } else {
              if (withDependentDefaultValues.contains(mappedName)) None
              else fieldInfo.defaultValue
            }.getOrElse(genNullValue[ft](fTpe :: types).asTerm)
          val valDef =
            if (withNullValuesOfDependentDefaults.contains(mappedName) ||
              !cfg.checkFieldDuplication && (fTpe <:< TypeRepr.of[AnyRef] || isOptOrSubtype(fTpe))) {
              val initSym = symbol(freshName("_i"), fTpe)
              val initValDef = ValDef(initSym, new Some(initVal.changeOwner(initSym)))
              initValDefs.addOne((mappedName, initValDef))
              readVarStats.addOne(initValDef)
              ValDef(sym, new Some(Ref(initSym)))
            } else ValDef(sym, new Some(initVal.changeOwner(sym)))
          readVars.addOne(valDef)
          readVarsMap.addOne((mappedName, valDef))
          readVarStats.addOne(valDef)
    }
    // Dependent default values are assigned in the order of params for missing fields only, after parsing of all fields.
    // Default values of transient fields are evaluated once in the same order and stored in local values, to pass the
    // same values to the constructor and to default methods of the following parameter lists
    val setDependentDefaultValues = new mutable.ListBuffer[Statement]
    val argss = genParamValues(typeInfo.paramLists, tpe, setDependentDefaultValues, (fieldInfo, reversedArgss) => {
      val i = fieldInfo.nonTransientFieldIndex
      val readVar = Ref(readVars(i).symbol)
      if (withDependentDefaultValues.contains(fieldInfo.mappedName)) {
        val isMissing =
          if (withNullValuesOfDependentDefaults.contains(fieldInfo.mappedName)) {
            val x = readVar.asExpr.asInstanceOf[Expr[AnyRef]]
            val nullVal = Ref(initValDefs(fieldInfo.mappedName).symbol).asExpr.asInstanceOf[Expr[AnyRef]]
            '{ $x eq $nullVal }
          } else {
            val n = Ref(paramVars(i >> 5).symbol).asExpr.asInstanceOf[Expr[Int]]
            val isAbsent = '{ ($n & ${Expr(1 << i)}) != 0 }
            val fTpe = fieldInfo.resolvedTpe
            optValueType(fTpe) match
              case Some(tpe1) if cfg.useDefaultForNullOrEmpty && findImplicitValueCodec(fTpe).isEmpty => tpe1.asType match
                case '[t1] => '{ $isAbsent || ${readVar.asExpr}.asInstanceOf[Opt[t1]].isEmpty }
              case _ => isAbsent
          }
        setDependentDefaultValues.addOne(If(isMissing.asTerm,
          Assign(readVar, genDefaultValue(fieldInfo, reversedArgss).get), Literal(UnitConstant())))
      }
      readVar
    })
    val construct = typeInfo.genNew(argss)
    val readFields =
      if (useDiscriminator) cfg.discriminatorFieldName.fold(fields) { n =>
        fields :+ new FieldInfo(Symbol.noSymbol, n, Symbol.noSymbol, None, stringTpe, false, true, paramVarNum)
      } else fields
    // Presence flags are updated by the field index before reading of values
    val updatesFlagsByIndex = paramVars.nonEmpty
    val readBlock = new mutable.ListBuffer[Statement]
    // The reference to the array of field names is read once before parsing, only if names are used for matching of
    // keys or for errors
    if (isMatchedByBytes || isShortObject || cfg.checkFieldDuplication && updatesFlagsByIndex || required.nonEmpty) {
      readBlock.addOne(ValDef(nsSym, new Some(withFieldNamesFor(readFieldNames))))
    }
    readBlock.addAll(readVarStats).addAll(paramVars)
    val discriminator =
      if (useDiscriminator && cfg.discriminatorFieldName.isDefined) {
        new Some(new ReadDiscriminator(
          if (cfg.checkFieldDuplication) {
            val valDef = ValDef(symbol("pd", booleanTpe, Flags.Mutable), new Some(Literal(BooleanConstant(true))))
            readBlock.addOne(valDef)
            new Some(Ref(valDef.symbol))
          } else None
        ))
      } else None

    // The variable with presence flags is selected by the field index divided by 32, while shifts use only 5 lower bits
    // of the index
    def genUpdateFlags(i: Expr[Int])(using Quotes): Expr[Unit] =
      if (!updatesFlagsByIndex) '{ () }
      else '{
        if ($i < ${Expr(paramVarNum)}) {
          val m = 1 << $i
          ${
            val updates = paramVars.map { paramVar =>
              val nTerm = Ref(paramVar.symbol)
              val n = nTerm.asExpr.asInstanceOf[Expr[Int]]
              if (cfg.checkFieldDuplication) '{
                if (($n & m) == 0) $in.duplicatedKeyError($ns($i))
                ${Assign(nTerm, '{ $n ^ m }.asTerm).asExpr.asInstanceOf[Expr[Unit]]}
              } else Assign(nTerm, '{ $n & ~m }.asTerm).asExpr.asInstanceOf[Expr[Unit]]
            }
            if (updates.size == 1) updates.head
            else {
              val cases = updates.map {
                var j = -1
                u =>
                  j += 1
                  CaseDef(if (j == lastParamVarIndex) Wildcard() else Literal(IntConstant(j)), None, u.asTerm)
              }
              Match('{ ($i >> 5): @scala.annotation.switch }.asTerm, cases.toList).asExpr.asInstanceOf[Expr[Unit]]
            }
          }
        }
      }

    def genReadValue(fieldInfo: FieldInfo)(using Quotes): Expr[Unit] =
      if (discriminator.isDefined && cfg.discriminatorFieldName.contains(fieldInfo.mappedName)) {
        discriminator.get.skip(in, fieldInfo.mappedName)
      } else {
        val fTpe = fieldInfo.resolvedTpe
        fTpe.asType match
          case '[ft] =>
            val tmpVar = Ref(readVarsMap(fieldInfo.mappedName).symbol)
            val allTypes = fTpe :: types
            // Default values of option and collection fields are used for missing fields only
            val default =
              if (!cfg.useDefaultForNullOrEmpty && fieldInfo.defaultValue.isDefined &&
                (isOption(fTpe, types) || isOptOrSubtype(fTpe) || isCollection(fTpe))) genNullValue[ft](allTypes)
              else initValDefs.get(fieldInfo.mappedName).fold(tmpVar)(initValDef => Ref(initValDef.symbol))
                .asExpr.asInstanceOf[Expr[ft]]
            val readVal =
              Assign(tmpVar, genReadVal(allTypes, default, fieldInfo.isStringified, false, in).asTerm).asExpr.asInstanceOf[Expr[Unit]]
            if (withNullChecksOfDependentDefaults.contains(fieldInfo.mappedName)) '{
              if ($in.isNextToken('n')) {
                $in.readNullOrError((), "expected value or null")
                ${Assign(tmpVar, Ref(initValDefs(fieldInfo.mappedName).symbol)).asExpr.asInstanceOf[Expr[Unit]]}
              } else {
                $in.rollbackToken()
                $readVal
              }
            } else readVal
      }

    // Sets `i` to an index of the field for the key in the internal char buffer, or to the number of keys for unexpected
    // ones. Keys of short objects are searched cyclically from the expected key at `i` to skip missing optional fields
    // faster. If the key was not matched by bytes with the expected one, the search starts from the next key and the
    // expected key is compared last (escaped keys are not matched by bytes). Keys of other objects are searched by hash
    // codes. For objects with more than 64 keys it is done in a separate method, because HotSpot doesn't compile methods
    // that exceed 8000 bytes of bytecode, while keys in the expected order don't need the search at all
    def genFindFieldIndex(l: Expr[Int], i: Expr[Int], s: Expr[Int])(using Quotes): Expr[Unit] = {
      val num = Expr(readFields.size)

      def set(v: Expr[Int]): Expr[Unit] = Assign(i.asTerm, v.asTerm).asExpr.asInstanceOf[Expr[Unit]]

      if (readFields.isEmpty) set(num)
      else if (isShortObject) {
        if (isMatchedByBytes) '{
          if ($l >= 0) {
            while ({
              ${set('{ $i + 1 })}
              if ($i >= $num) ${set('{ 0 })}
              !$in.isCharBufEqualsTo($l, $ns($i)) && ($i != $s || { ${set(num)}; false })
            }) ()
          }
        } else '{
          while (!$in.isCharBufEqualsTo($l, $ns($i)) && {
            ${set('{ $i + 1 })}
            if ($i >= $num) ${set('{ 0 })}
            $i != $s || { ${set(num)}; false }
          }) ()
        }
      } else {
        def genSearch[R: Type](in: Expr[JsonReader], l: Expr[Int], default: Expr[R], found: Expr[Int] => Expr[R])(using Quotes): Term =
          val hashCode = (fieldInfo: FieldInfo) =>
            JsonReader.toHashCode(fieldInfo.mappedName.toCharArray, fieldInfo.mappedName.length)
          val cases = groupByOrdered(readFields)(hashCode).map { case (hash, fieldInfos) =>
            CaseDef(Literal(IntConstant(hash)), None, fieldInfos.foldRight(default) { (fieldInfo, acc) => '{
              if ($in.isCharBufEqualsTo($l, ${Expr(fieldInfo.mappedName)})) ${found(Expr(fieldInfo.nonTransientFieldIndex))}
              else $acc
            }}.asTerm)
          } :+ CaseDef(Wildcard(), None, default.asTerm)
          Match('{ $in.charBufToHashCode($l): @scala.annotation.switch }.asTerm, cases.toList)

        val setIndex =
          if (readFields.size <= 64) '{
            ${set(num)}
            ${genSearch(in, l, '{ () }, set).asExpr.asInstanceOf[Expr[Unit]]}
          } else {
            val sym = Symbol.newMethod(localDefsOwner, freshName("k"),
              MethodType("in" :: "l" :: Nil)(_ => jsonReaderTpe :: intTpe :: Nil, _ => intTpe))
            addLocalMethod(sym) { params =>
              val List(in, l) = params
              genSearch(in.asExpr.asInstanceOf[Expr[JsonReader]], l.asExpr.asInstanceOf[Expr[Int]], num, identity)
            }
            set(Apply(Ref(sym), in.asTerm :: l.asTerm :: Nil).asExpr.asInstanceOf[Expr[Int]])
          }
        if (isMatchedByBytes) '{ if ($l >= 0) $setIndex }
        else setIndex
      }
    }

    def genReadFields(l: Expr[Int], i: Expr[Int], s: Expr[Int])(using Quotes): Expr[Unit] = {
      // After skipping of an unexpected key the next expected key stays the same: `s + num - 1` turns to `s` on the next
      // iteration
      val handleUnexpectedField =
        if (!cfg.skipUnexpectedFields || readFields.isEmpty) unexpectedFieldHandler(in, l)
        else '{
          ${unexpectedFieldHandler(in, l)}
          ${Assign(i.asTerm, '{ $s + ${Expr(readFields.size - 1)} }.asTerm).asExpr.asInstanceOf[Expr[Unit]]}
        }
      // Folding from right preserves the order of codec generation and reporting of compile-time errors
      val cases = readFields.foldRight(CaseDef(Wildcard(), None, handleUnexpectedField.asTerm) :: Nil) {
        (fieldInfo, acc) => CaseDef(Literal(IntConstant(fieldInfo.nonTransientFieldIndex)), None, genReadValue(fieldInfo).asTerm) :: acc
      }
      '{
        ${genUpdateFlags(i)}
        ${Match('{ $i: @scala.annotation.switch }.asTerm, cases).asExpr.asInstanceOf[Expr[Unit]]}
      }
    }

    // The length of the key `l` is not used when there are no fields and unexpected keys are skipped, and the index of the
    // expected key `s` is used only for the cyclic search and for skipping of unexpected keys
    def genReadKeyAndFields(i: Expr[Int])(using Quotes): Expr[Unit] = {
      val readKeyAsCharBuf =
        if (isMatchedByBytes) '{ $in.readKeyAsCharBufOrNonEscapedAsciiMatch($ns($i)) }
        else '{ $in.readKeyAsCharBuf() }
      val unused = '{ -1 }
      if (readFields.isEmpty && cfg.skipUnexpectedFields) '{
        $readKeyAsCharBuf
        ${genFindFieldIndex(unused, i, unused)}
        ${genReadFields(unused, i, unused)}
      } else if (isShortObject || cfg.skipUnexpectedFields) '{
        val l = $readKeyAsCharBuf
        val s = $i
        ${genFindFieldIndex('l, i, 's)}
        ${genReadFields('l, i, 's)}
      } else '{
        val l = $readKeyAsCharBuf
        ${genFindFieldIndex('l, i, unused)}
        ${genReadFields('l, i, unused)}
      }
    }

    // Keys are expected in the order of writing: the discriminator (the last in the array) first, then fields in the order
    // of definition. The next expected key after the last one is the first key, so that `i` is always a valid index of
    // the expected key
    val num = Expr(readFields.size)
    If('{ $in.isNextToken('{') }.asTerm,
      Block(readBlock.addOne({
        '{
          if (!$in.isNextToken('}')) {
            $in.rollbackToken()
            var i = -1
            while (i < 0 || $in.isNextToken(',')) {
              ${
                val next = '{
                  i += 1
                  if (i >= $num) i -= $num
                }
                // The discriminator key at the last index is expected first
                if (readFields.size > paramVarNum) '{
                  if (i < 0) i = ${Expr(paramVarNum)}
                  else $next
                } else next
              }
              ${genReadKeyAndFields('i)}
            }
            if (!$in.isCurrentToken('}')) $in.objectEndOrCommaError()
          }
        }
      }.asTerm.changeOwner(Symbol.spliceOwner)).addAll(checkReqVars).addAll(setDependentDefaultValues).toList, construct),
      '{ $in.readNullOrTokenError($default, '{') }.asTerm).asExpr.asInstanceOf[Expr[T]]
  }

  private def genReadNumber[N: Type](isStringified: Boolean, in: Expr[JsonReader])
                                    (readString: Expr[N], readNumber: Expr[N])(using Quotes): Expr[N] =
    if (cfg.allowStringifiedNumbers) '{
      if ($in.isNextToken('"')) {
        $in.rollbackToken()
        $readString
      } else {
        $in.rollbackToken()
        $readNumber
      }
    } else if (isStringified) readString
    else readNumber

  private def genReadAnyNumber(isStringified: Boolean, digitsLimit: Int,
                               in: Expr[JsonReader])(using Quotes): Expr[java.lang.Number] = {
    val scaleLimit = Expr(cfg.bigDecimalScaleLimit)
    val limit = Expr(digitsLimit)
    genReadNumber(isStringified, in)('{ $in.readStringAsNumber(null.asInstanceOf[java.lang.Number], MathContext.UNLIMITED, $scaleLimit, $limit) },
      '{ $in.readNumber(null.asInstanceOf[java.lang.Number], MathContext.UNLIMITED, $scaleLimit, $limit) })
  }

  private def genReadInteger[N: Type](tpe: TypeRepr, zero: Expr[N], isStringified: Boolean, in: Expr[JsonReader])
                                     (readString: Expr[N], readNumber: Expr[N])
                                     (fromLong: Quotes ?=> (Expr[JsonReader], Expr[Long], Expr[String]) => Expr[N])(using Quotes): Expr[N] =
    if (cfg.allowDecimalNotationForIntegers) {
      // Decoding methods are never generated for primitive types, so their keys are free to use here
      withDecoderFor(new DecoderMethodKey(tpe, isStringified, false), zero, in) { (in, _) =>
        val msg = Expr(s"value is too large for ${tpe.typeSymbol.name.toLowerCase}")
        '{
          ${genReadAnyNumber(isStringified, cfg.bigDecimalDigitsLimit, in)} match {
            case l: java.lang.Long => ${fromLong(in, '{ l.longValue }, msg)}
            case bd: java.math.BigDecimal =>
              if (bd.signum == 0) $zero
              else {
                if (bd.precision - bd.scale > 19) $in.decodeError($msg)
                ${fromLong(in, '{
                  try bd.longValueExact catch {
                    case _: ArithmeticException =>
                      // Trailing zeros are stripped on the error path only to distinguish fractions from overflows
                      $in.decodeError(if (bd.stripTrailingZeros.scale > 0) "illegal number" else $msg)
                  }
                }, msg)}
              }
            case bi: java.math.BigInteger =>
              if (bi.bitLength > 63) $in.decodeError($msg)
              ${fromLong(in, '{ bi.longValue }, msg)}
            case _ => $in.decodeError($msg)
          }
        }
      }
    } else genReadNumber(isStringified, in)(readString, readNumber)

  private def genReadByteValue(isStringified: Boolean, in: Expr[JsonReader])(using Quotes): Expr[Byte] =
    genReadInteger(byteTpe, Expr(0: Byte), isStringified, in)('{ $in.readStringAsByte() }, '{ $in.readByte() }) { (in, x, msg) =>
      '{ val v = $x; if (v.toByte != v) $in.decodeError($msg); v.toByte }
    }

  private def genReadShortValue(isStringified: Boolean, in: Expr[JsonReader])(using Quotes): Expr[Short] =
    genReadInteger(shortTpe, Expr(0: Short), isStringified, in)('{ $in.readStringAsShort() }, '{ $in.readShort() }) { (in, x, msg) =>
      '{ val v = $x; if (v.toShort != v) $in.decodeError($msg); v.toShort }
    }

  private def genReadIntValue(isStringified: Boolean, in: Expr[JsonReader])(using Quotes): Expr[Int] =
    genReadInteger(intTpe, Expr(0), isStringified, in)('{ $in.readStringAsInt() }, '{ $in.readInt() }) { (in, x, msg) =>
      '{ val v = $x; if (v.toInt != v) $in.decodeError($msg); v.toInt }
    }

  private def genReadLongValue(isStringified: Boolean, in: Expr[JsonReader])(using Quotes): Expr[Long] =
    genReadInteger(longTpe, Expr(0L), isStringified, in)('{ $in.readStringAsLong() }, '{ $in.readLong() })((_, x, _) => x)

  private def genReadBigInt(isStringified: Boolean, default: Expr[BigInt], in: Expr[JsonReader])(using Quotes): Expr[BigInt] = {
    val digitsLimit = Expr(cfg.bigIntDigitsLimit)
    if (cfg.allowDecimalNotationForIntegers) {
      withDecoderFor(new DecoderMethodKey(TypeRepr.of[BigInt], isStringified, false), default, in) { (in, default) =>
        '{
          if ($in.isNextToken('n')) $in.readNullOrError($default, "illegal number")
          else {
            $in.rollbackToken()
            ${genReadAnyNumber(isStringified, cfg.bigIntDigitsLimit, in)} match {
              case l: java.lang.Long => BigInt(l.longValue)
              case bi: java.math.BigInteger => new BigInt(bi)
              case bd: java.math.BigDecimal =>
                if (bd.signum == 0) BigInt(0)
                else {
                  if (bd.stripTrailingZeros.scale > 0) $in.decodeError("illegal number")
                  if (bd.precision - bd.scale >= $digitsLimit) $in.decodeError("value exceeds limit for number of digits")
                  new BigInt(bd.toBigIntegerExact)
                }
            }
          }
        }
      }
    } else {
      genReadNumber(isStringified, in)('{ $in.readStringAsBigInt($default, $digitsLimit) },
        '{ $in.readBigInt($default, $digitsLimit) })
    }
  }

  private def genReadConstType[T: Type](tpe: TypeRepr, isStringified: Boolean, in: Expr[JsonReader])(using Quotes): Expr[T] = {
    tpe match
      case ConstantType(StringConstant(v)) =>
        '{ if (!$in.isCharBufEqualsTo($in.readStringAsCharBuf(), ${Expr(v)})) $in.decodeError(${Expr(s"expected value: \"$v\"")}); ${Expr(v)} }
      case ConstantType(BooleanConstant(v)) =>
        if (isStringified)
          '{ if ($in.readStringAsBoolean() != ${Expr(v)}) $in.decodeError(${Expr(s"expected value: \"$v\"")}); ${Expr(v)} }
        else
          '{ if ($in.readBoolean() != ${Expr(v)}) $in.decodeError(${Expr(s"expected value: $v")}); ${Expr(v)} }
      case ConstantType(ByteConstant(v)) =>
        val msg = Expr(if (isStringified) s"expected value: \"$v\"" else s"expected value: $v")
        val readVal = genReadByteValue(isStringified, in)
        '{ if ($readVal != ${Expr(v)}) $in.decodeError($msg); ${Expr(v)} }
      case ConstantType(ShortConstant(v)) =>
        val msg = Expr(if (isStringified) s"expected value: \"$v\"" else s"expected value: $v")
        val readVal = genReadShortValue(isStringified, in)
        '{ if ($readVal != ${Expr(v)}) $in.decodeError($msg); ${Expr(v)} }
      case ConstantType(IntConstant(v)) =>
        val msg = Expr(if (isStringified) s"expected value: \"$v\"" else s"expected value: $v")
        val readVal = genReadIntValue(isStringified, in)
        '{ if ($readVal != ${Expr(v)}) $in.decodeError($msg); ${Expr(v)} }
      case ConstantType(LongConstant(v)) =>
        val msg = Expr(if (isStringified) s"expected value: \"$v\"" else s"expected value: $v")
        val readVal = genReadLongValue(isStringified, in)
        '{ if ($readVal != ${Expr(v)}) $in.decodeError($msg); ${Expr(v)} }
      case ConstantType(FloatConstant(v)) =>
        val msg = Expr(if (isStringified) s"expected value: \"$v\"" else s"expected value: $v")
        val readVal = genReadNumber(isStringified, in)('{ $in.readStringAsFloat() }, '{ $in.readFloat() })
        '{ if ($readVal != ${Expr(v)}) $in.decodeError($msg); ${Expr(v)} }
      case ConstantType(DoubleConstant(v)) =>
        val msg = Expr(if (isStringified) s"expected value: \"$v\"" else s"expected value: $v")
        val readVal = genReadNumber(isStringified, in)('{ $in.readStringAsDouble() }, '{ $in.readDouble() })
        '{ if ($readVal != ${Expr(v)}) $in.decodeError($msg); ${Expr(v)} }
      case ConstantType(CharConstant(v)) =>
        '{ if ($in.readChar() != ${Expr(v)}) $in.decodeError(${Expr(s"expected value: \"$v\"")}); ${Expr(v)} }
      case _ => cannotFindValueCodecError(tpe)
  }.asInstanceOf[Expr[T]]

  private def genReadLiteralUnion[T: Type](tpe: TypeRepr, isStringified: Boolean, in: Expr[JsonReader],
                                           default: Expr[T])(using Quotes): Expr[T] =
    unionTypes(tpe).head match
      case ConstantType(StringConstant(_)) => '{
        if ($in.isNextToken('"')) {
          $in.rollbackToken()
          val l = $in.readStringAsCharBuf()
          ${genMatchStringLiteral[T](tpe, in, 'l)}
        } else $in.readNullOrTokenError($default, '"')
      }
      case ConstantType(BooleanConstant(_)) =>
        genMatchLiteral(tpe, if (isStringified) '{ $in.readStringAsBoolean() } else '{ $in.readBoolean() }, in)
      case ConstantType(IntConstant(_)) => genMatchLiteral(tpe, genReadIntValue(isStringified, in), in)
      case ConstantType(LongConstant(_)) => genMatchLiteral(tpe, genReadLongValue(isStringified, in), in)
      case ConstantType(FloatConstant(_)) =>
        genMatchLiteral(tpe, genReadNumber(isStringified, in)('{ $in.readStringAsFloat() }, '{ $in.readFloat() }), in)
      case ConstantType(DoubleConstant(_)) =>
        genMatchLiteral(tpe, genReadNumber(isStringified, in)('{ $in.readStringAsDouble() }, '{ $in.readDouble() }), in)
      case ConstantType(CharConstant(_)) => genMatchLiteral(tpe, '{ $in.readChar() }, in)
      case _ => cannotFindValueCodecError(tpe)

  private def genReadValForGrowable[G <: Growable[V]: Type, V: Type](types: List[TypeRepr], isStringified: Boolean,
                                                                     x: Expr[G], in: Expr[JsonReader])(using Quotes): Expr[Unit] =
      '{ $x.addOne(${genReadVal(types, genNullValue[V](types), isStringified, false, in)}) }

  // Results are cast because with explicit nulls the compiler treats values returned by Java methods as nullable
  private def genArraysCopyOf[T: Type](tpe: TypeRepr, x: Expr[Array[T]], newLen: Expr[Int])(using Quotes): Expr[Array[T]] = {
    if (tpe =:= booleanTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Boolean]]]}, $newLen).asInstanceOf[Array[Boolean]] }
    else if (tpe =:= byteTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Byte]]]}, $newLen).asInstanceOf[Array[Byte]] }
    else if (tpe =:= shortTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Short]]]}, $newLen).asInstanceOf[Array[Short]] }
    else if (tpe =:= intTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Int]]]}, $newLen).asInstanceOf[Array[Int]] }
    else if (tpe =:= longTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Long]]]}, $newLen).asInstanceOf[Array[Long]] }
    else if (tpe =:= floatTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Float]]]}, $newLen).asInstanceOf[Array[Float]] }
    else if (tpe =:= doubleTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Double]]]}, $newLen).asInstanceOf[Array[Double]] }
    else if (tpe =:= charTpe) '{ java.util.Arrays.copyOf(${x.asInstanceOf[Expr[Array[Char]]]}, $newLen).asInstanceOf[Array[Char]] }
    else if (tpe <:< anyRefTpe) '{
      java.util.Arrays.copyOf($x.asInstanceOf[Array[AnyRef & T] & Array[(AnyRef & T) | Null]], $newLen).asInstanceOf[Array[AnyRef & T]]
    }
    else fail(s"Can't find Arrays.copyOf for ${tpe.show}")
  }.asInstanceOf[Expr[Array[T]]]

  private def genReadVal[T: Type](types: List[TypeRepr], default: Expr[T], isStringified: Boolean,
                                  useDiscriminator: Boolean, in: Expr[JsonReader],
                                  isAdtLeaf: Boolean = false)(using Quotes): Expr[T] = {
    val tpe = types.head
    val implValueCodec = findImplicitValueCodec(tpe, isAdtLeaf)
    if (implValueCodec.isDefined) '{ ${implValueCodec.get.asInstanceOf[Expr[JsonValueCodec[T]]]}.decodeValue($in, $default) }
    else if (nonNullType(tpe).isDefined) {
      val tpe1 = nonNullType(tpe).get
      val types1 = tpe1 :: types.tail
      if (findImplicitValueCodec(tpe1).isEmpty) checkRecursionInTypes(types1)
      checkEmptyValues(tpe, tpe1, types.tail)
      tpe1.asType match
        case '[t1] =>
          withOptionalDecoderFor(types, isStringified, default, in) { (in, _) =>
            '{
              if ($in.isNextToken('n')) {
                $in.readNullOrError((), "expected value or null")
                null.asInstanceOf[T]
              } else {
                $in.rollbackToken()
                ${genReadVal[t1](types1, genNullValue[t1](types1), isStringified, false, in)}.asInstanceOf[T]
              }
            }
          }
    } else if (isOpt(tpe)) {
      checkRecursionInTypes(types)
      val tpe1 = typeArg1(tpe)
      if (!isSupportedByOpt(tpe1)) unsupportedOptValueError(tpe)
      checkEmptyValues(tpe, tpe1, types.tail)
      val types1 = tpe1 :: types
      tpe1.asType match
        case '[t1] => withOptionalDecoderFor(types, isStringified, default, in) { (in, default) =>
          val readVal1 = genReadVal[t1](types1, genNullValue[t1](types1), isStringified, false, in)
          '{
            if ($in.isNextToken('n')) {
              $in.readNullOrError((), "expected value or null")
              $default
            } else {
              $in.rollbackToken()
              ${
                if (tpe1 <:< booleanTpe || isDecimal64OrSubtype(tpe1) || tpe1 <:< TypeRepr.of[AnyRef] || isOpaqueReferenceOrSubtype(tpe1)) {
                  '{ Opt.unchecked[t1]($readVal1).asInstanceOf[T] }
                } else '{
                  val x = Opt.unchecked[t1]($readVal1)
                  if (!x.isDefined) $in.decodeError("illegal value")
                  x.asInstanceOf[T]
                }
              }
            }
          }
        }
    } else if (isOpaque(tpe)) {
      val sTpe = opaqueDealias(tpe)
      sTpe.asType match
        case '[s] =>
          val newDefault = '{ $default.asInstanceOf[s] }.asInstanceOf[Expr[s]]
          '{ ${genReadVal[s](sTpe :: types.tail, newDefault, isStringified, useDiscriminator, in)}.asInstanceOf[T] }
    } else if (isLiteralUnion(tpe)) withDecoderFor(new DecoderMethodKey(tpe, isStringified, false), default, in) { (in, default) =>
      genReadLiteralUnion(tpe, isStringified, in, default)
    } else if (isUnion(tpe)) {
      val tpe1 = unionValueType(tpe)
      tpe1.asType match
        case '[t1] =>
          val newDefault = '{ $default.asInstanceOf[t1] }.asInstanceOf[Expr[t1]]
          '{ ${genReadVal[t1](tpe1 :: types.tail, newDefault, isStringified, useDiscriminator, in)}.asInstanceOf[T] }
    } else if (tpe =:= stringTpe) '{ $in.readString(${default.asInstanceOf[Expr[String]]}) }
    else if (tpe =:= booleanTpe) {
      if (isStringified) '{ $in.readStringAsBoolean() }
      else '{ $in.readBoolean() }
    } else if (tpe =:= byteTpe) {
      genReadByteValue(isStringified, in)
    } else if (tpe =:= shortTpe) {
      genReadShortValue(isStringified, in)
    } else if (tpe =:= intTpe) {
      genReadIntValue(isStringified, in)
    } else if (tpe =:= longTpe) {
      genReadLongValue(isStringified, in)
    } else if (tpe =:= floatTpe) {
      genReadNumber(isStringified, in)('{ $in.readStringAsFloat() }, '{ $in.readFloat() })
    } else if (tpe =:= doubleTpe) {
      genReadNumber(isStringified, in)('{ $in.readStringAsDouble() }, '{ $in.readDouble() })
    } else if (tpe =:= charTpe) '{ $in.readChar() }
    else if (tpe =:= TypeRepr.of[java.lang.Boolean]) {
      if (isStringified) '{ java.lang.Boolean.valueOf($in.readStringAsBoolean()) }
      else '{ java.lang.Boolean.valueOf($in.readBoolean()) }
    } else if (tpe =:= TypeRepr.of[java.lang.Byte]) {
      '{ java.lang.Byte.valueOf(${genReadByteValue(isStringified, in)}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Short]) {
      '{ java.lang.Short.valueOf(${genReadShortValue(isStringified, in)}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Integer]) {
      '{ java.lang.Integer.valueOf(${genReadIntValue(isStringified, in)}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Long]) {
      '{ java.lang.Long.valueOf(${genReadLongValue(isStringified, in)}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Float]) {
      '{ java.lang.Float.valueOf(${genReadNumber(isStringified, in)('{ $in.readStringAsFloat() }, '{ $in.readFloat() })}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Double]) {
      '{ java.lang.Double.valueOf(${genReadNumber(isStringified, in)('{ $in.readStringAsDouble() }, '{ $in.readDouble() })}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Character]) '{ java.lang.Character.valueOf($in.readChar()) }
    else if (tpe =:= TypeRepr.of[BigInt]) {
      val tDefault = default.asInstanceOf[Expr[BigInt]]
      genReadBigInt(isStringified, tDefault, in)
    } else if (tpe =:= TypeRepr.of[BigDecimal]) {
      val mc = withMathContextFor(cfg.bigDecimalPrecision)
      val tDefault = default.asInstanceOf[Expr[BigDecimal]]
      val scaleLimit = Expr(cfg.bigDecimalScaleLimit)
      val digitsLimit = Expr(cfg.bigDecimalDigitsLimit)
      genReadNumber(isStringified, in)('{ $in.readStringAsBigDecimal($tDefault, $mc, $scaleLimit, $digitsLimit) },
        '{ $in.readBigDecimal($tDefault, $mc, $scaleLimit, $digitsLimit) })
    } else if (tpe =:= TypeRepr.of[java.util.UUID]) '{ $in.readUUID(${default.asInstanceOf[Expr[java.util.UUID]]}) }
    else if (tpe =:= TypeRepr.of[Duration]) '{ $in.readDuration(${default.asInstanceOf[Expr[Duration]]}) }
    else if (tpe =:= TypeRepr.of[Instant]) '{ $in.readInstant(${default.asInstanceOf[Expr[Instant]]}) }
    else if (tpe =:= TypeRepr.of[LocalDate]) '{ $in.readLocalDate(${default.asInstanceOf[Expr[LocalDate]]}) }
    else if (tpe =:= TypeRepr.of[LocalDateTime]) '{ $in.readLocalDateTime(${default.asInstanceOf[Expr[LocalDateTime]]}) }
    else if (tpe =:= TypeRepr.of[LocalTime]) '{ $in.readLocalTime(${default.asInstanceOf[Expr[LocalTime]]}) }
    else if (tpe =:= TypeRepr.of[MonthDay]) '{ $in.readMonthDay(${default.asInstanceOf[Expr[MonthDay]]}) }
    else if (tpe =:= TypeRepr.of[OffsetDateTime]) '{ $in.readOffsetDateTime(${default.asInstanceOf[Expr[OffsetDateTime]]}) }
    else if (tpe =:= TypeRepr.of[OffsetTime]) '{ $in.readOffsetTime(${default.asInstanceOf[Expr[OffsetTime]]}) }
    else if (tpe =:= TypeRepr.of[Period]) '{ $in.readPeriod(${default.asInstanceOf[Expr[Period]]}) }
    else if (tpe =:= TypeRepr.of[Year]) '{ $in.readYear(${default.asInstanceOf[Expr[Year]]}) }
    else if (tpe =:= TypeRepr.of[YearMonth]) '{ $in.readYearMonth(${default.asInstanceOf[Expr[YearMonth]]}) }
    else if (tpe =:= TypeRepr.of[ZonedDateTime]) '{ $in.readZonedDateTime(${default.asInstanceOf[Expr[ZonedDateTime]]}) }
    else if (tpe =:= TypeRepr.of[ZoneId]) '{ $in.readZoneId(${default.asInstanceOf[Expr[ZoneId]]}) }
    else if (tpe =:= TypeRepr.of[ZoneOffset]) '{ $in.readZoneOffset(${default.asInstanceOf[Expr[ZoneOffset]]}) }
    else if ({
      checkRecursionInTypes(types)
      isOption(tpe, types.tail)
    }) {
      val tpe1 = typeArg1(tpe)
      tpe1.asType match
        case '[t1] => withOptionalDecoderFor(types, isStringified, default, in) { (in, default) =>
          val nullValue =
            if (cfg.skipNestedOptionValues && cfg.distinguishNullAndMissingNestedOptions &&
              tpe <:< TypeRepr.of[Option[Option[?]]]) '{ new Some(None) }.asInstanceOf[Expr[T]]
            else default
          val types1 = tpe1 :: types
          val readVal1 = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
          '{
            if ($in.isNextToken('n')) $in.readNullOrError($nullValue, "expected value or null")
            else {
              $in.rollbackToken()
              new Some($readVal1)
            }
          }.asInstanceOf[Expr[T]]
        }
    } else if (isValueClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
      val tpe1 = valueClassValueType(tpe)
      tpe1.asType match
        case '[t1] =>
          val types1 = tpe1 :: types
          val readVal = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
          genNewValueClass(tpe, readVal.asTerm).asExpr
    } else {
      val isColl = isCollection(tpe)
      val methodKey = new DecoderMethodKey(tpe, isStringified && isStringifiable(tpe), useDiscriminator)
      if (isColl) {
        if (tpe <:< arrayOfWildcardTpe || isIArray(tpe) || tpe <:< TypeRepr.of[immutable.ArraySeq[?]] ||
          tpe <:< TypeRepr.of[mutable.ArraySeq[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          val types1 = tpe1 :: types
          // Immutable arrays are copied without `Arrays.copyOf` to pass separation checking of Scala 3
          val newArrayOnChange = isIArray(tpe) || tpe <:< TypeRepr.of[immutable.ArraySeq[?]] || (tpe1 match
            case _: AppliedType => true
            case _ => isNullable(tpe1) || isValueClass(tpe1) || isOpaque(tpe1) || isDecimal64(tpe1) || isConstType(tpe1) ||
              isLiteralUnion(tpe1) || isTypeRef(tpe1))
          tpe1.asType match
            case '[t1] =>
              (if (tpe <:< TypeRepr.of[immutable.ArraySeq[?]]) {
                genReadArray(l => genNewArray[t1](l), newArrayOnChange, (x, l) => genArraysCopyOf[t1](tpe1, x, l), (x, i, l, resize) => '{
                  if ($i == $l) {
                    ${Assign(l.asTerm, '{ $l << 1 }.asTerm).asExpr}
                    ${resize(l, i)}
                  }
                  $x($i) = ${genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)}
                }, default.asInstanceOf[Expr[immutable.ArraySeq[t1]]], (x, i, l, resize) => '{
                  if ($i != $l) ${resize(i, i)}
                  immutable.ArraySeq.unsafeWrapArray[t1]($x)
                }.asInstanceOf[Expr[immutable.ArraySeq[t1]]], in)
              } else if (tpe <:< TypeRepr.of[mutable.ArraySeq[?]]) {
                genReadArray(l => genNewArray[t1](l), newArrayOnChange, (x, l) => genArraysCopyOf[t1](tpe1, x, l), (x, i, l, resize) => '{
                  if ($i == $l) {
                    ${Assign(l.asTerm, '{ $l << 1 }.asTerm).asExpr}
                    ${resize(l, i)}
                  }
                  $x($i) = ${genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)}
                }, default.asInstanceOf[Expr[mutable.ArraySeq[t1]]], (x, i, l, resize) => '{
                  if ($i != $l) ${resize(i, i)}
                  mutable.ArraySeq.make[t1]($x)
                }.asInstanceOf[Expr[mutable.ArraySeq[t1]]], in)
              } else if (isIArray(tpe)) {
                genReadArray(l => genNewArray[t1](l), newArrayOnChange, (x, l) => genArraysCopyOf[t1](tpe1, x, l), (x, i, l, resize) => '{
                  if ($i == $l) {
                    ${Assign(l.asTerm, '{ $l << 1 }.asTerm).asExpr}
                    ${resize(l, i)}
                  }
                  $x($i) = ${genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)}
                }, default.asInstanceOf[Expr[IArray[t1]]], (x, i, l, resize) => '{
                  if ($i != $l) ${resize(i, i)}
                  $x.asInstanceOf[IArray[t1]]
                }.asInstanceOf[Expr[IArray[t1]]], in)
              } else {
                genReadArray(l => genNewArray[t1](l), newArrayOnChange, (x, l) => genArraysCopyOf[t1](tpe1, x, l), (x, i, l, resize) => '{
                  if ($i == $l) {
                    ${Assign(l.asTerm, '{ $l << 1 }.asTerm).asExpr}
                    ${resize(l, i)}
                  }
                  $x($i) = ${genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)}
                }, default.asInstanceOf[Expr[Array[t1]]], (x, i, l, resize) => '{
                  if ($i != $l) ${resize(i, i)}
                  $x
                }.asInstanceOf[Expr[Array[t1]]], in)
              }).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[immutable.IntMap[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          val types1 = tpe1 :: types
          tpe1.asType match
            case '[t1] =>
              val readVal = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
              val readKey =
                if (!cfg.mapAsArray) '{ $in.readKeyAsInt() }
                else genReadIntValue(isStringified, in)
              genReadIntMap(tpe, readKey, readVal, in, default.asInstanceOf[Expr[immutable.IntMap[t1]]]).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[mutable.LongMap[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          val types1 = tpe1 :: types
          tpe1.asType match
            case '[t1] =>
              val tDefault = default.asInstanceOf[Expr[mutable.LongMap[t1]]]
              val newBuilder = scalaCollectionEmpty(tpe, tpe1).asExpr.asInstanceOf[Expr[mutable.LongMap[t1]]]
              val readVal = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
              (if (cfg.mapAsArray) {
                val readKey =
                  genReadLongValue(isStringified, in)
                genReadMapAsArray(newBuilder,
                  x => '{ $x.update($readKey, { if ($in.isNextToken(',')) $readVal else $in.commaError() }) },
                  identity, in, tDefault)
              } else {
                genReadMap(newBuilder, x => '{ $x.update($in.readKeyAsLong(), $readVal) }, identity, in, tDefault)
              }).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[immutable.LongMap[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          val types1 = tpe1 :: types
          tpe1.asType match
            case '[t1] =>
              val readVal = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
              val readKey =
                if (!cfg.mapAsArray) '{ $in.readKeyAsLong() }
                else genReadLongValue(isStringified, in)
              genReadLongMap(tpe, readKey, readVal, in, default.asInstanceOf[Expr[immutable.LongMap[t1]]]).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[mutable.Map[?, ?]] ||
            tpe <:< TypeRepr.of[mutable.CollisionProofHashMap[?, ?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          val tpe2 = typeArg2(tpe)
          tpe1.asType match { case '[t1] =>
            tpe2.asType match { case '[t2] =>
              val types1 = tpe1 :: types
              val types2 = tpe2 :: types
              val tDefault = default.asInstanceOf[Expr[T & mutable.Map[t1, t2]]]
              val emptyMapNoArgs = scalaMapEmpty(tpe, tpe1, tpe2)
              val newBuilder =
                (if (tpe <:< TypeRepr.of[mutable.SortedMap[?, ?]] || tpe <:< TypeRepr.of[mutable.CollisionProofHashMap[?, ?]]) {
                  Apply(emptyMapNoArgs, List(summonOrdering(tpe1)))
                } else emptyMapNoArgs).asExpr.asInstanceOf[Expr[T & mutable.Map[t1, t2]]]
              val readVal2 = genReadVal(types2, genNullValue[t2](types2), isStringified, false, in)
              (if (cfg.mapAsArray) {
                val readVal1 = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
                genReadMapAsArray(newBuilder,
                  x => '{ $x.update($readVal1, { if ($in.isNextToken(',')) $readVal2 else $in.commaError() }) }, identity, in, tDefault)
              } else {
                genReadMap(newBuilder, x => '{ $x.update(${genReadKey[t1](types1, in)}, $readVal2) }, identity, in, tDefault)
              }).asInstanceOf[Expr[T]]
            }
          }
        } else if (tpe <:< TypeRepr.of[collection.Map[?, ?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          val tpe2 = typeArg2(tpe)
          tpe1.asType match { case '[t1] =>
            tpe2.asType match { case '[t2] =>
              val types1 = tpe1 :: types
              val types2 = tpe2 :: types
              val readVal2 = genReadVal(types2, genNullValue[t2](types2), isStringified, false, in)
              val newBuilder =
                (if (tpe <:< TypeRepr.of[collection.SortedMap[?, ?]]) Apply(scalaMapBuilder(tpe, tpe1, tpe2), List(summonOrdering(tpe1))).asExpr
                else if (tpe <:< TypeRepr.of[immutable.TreeSeqMap[?, ?]]) '{ immutable.TreeSeqMap.newBuilder[t1, t2] }
                else scalaMapBuilder(tpe, tpe1, tpe2).asExpr).asInstanceOf[Expr[mutable.Builder[(t1, t2), T & collection.Map[t1, t2]]]]
              (if (cfg.mapAsArray) {
                val readVal1 = genReadVal(types1, genNullValue[t1](types1), isStringified, false, in)
                genReadMapAsArray(newBuilder,
                  x => '{ $x.addOne(new Tuple2($readVal1, { if ($in.isNextToken(',')) $readVal2 else $in.commaError() })): Unit},
                  x => '{ $x.result() }, in, default)
              } else {
                val readKey = genReadKey[t1](types1, in)
                genReadMap(newBuilder, x => '{ $x.addOne(new Tuple2($readKey, $readVal2)): Unit },
                  x => '{ $x.result() }, in, default)
              }).asInstanceOf[Expr[T]]
            }
          }
        } else if (tpe <:< TypeRepr.of[BitSet]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val readVal =
            genReadIntValue(isStringified, in)
          withMutableArray[Long, T] { (x, setX) =>
            withMutableArray[Long, T] { (ox, setOx) =>
            '{
              if ($in.isNextToken('[')) {
                if ($in.isNextToken(']')) $default
                else {
                  $in.rollbackToken()
                  ${setX('{ new Array[Long](2) })}
                  while ({
                    val v = $readVal
                    if (v < 0 || v >= ${Expr(cfg.bitSetValueLimit)}) $in.decodeError("illegal value for bit set")
                    val i = v >>> 6
                    if (i >= $x.length) {
                      ${setOx(x)}
                      ${setX('{ new Array[Long](java.lang.Integer.highestOneBit(i) << 1) })}
                      System.arraycopy($ox, 0, $x, 0, $ox.length)
                    }
                    $x(i) = $x(i) | 1L << v
                    $in.isNextToken(',')
                  }) ()
                  if ($in.isCurrentToken(']')) ${
                    if (tpe <:< TypeRepr.of[mutable.BitSet]) '{ mutable.BitSet.fromBitMaskNoCopy($x) }
                    else '{ immutable.BitSet.fromBitMaskNoCopy($x) }
                  }.asInstanceOf[T] else $in.arrayEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(default, Expr('['.toByte), in)}
            }
            }
          }
        } else if (tpe <:< TypeRepr.of[mutable.Set[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val tDefault = default.asInstanceOf[Expr[T & mutable.Set[t1]]]
              val emptySetNoOrdering = scalaCollectionEmpty(tpe, tpe1)
              val emptySet =
                (if (tpe <:< TypeRepr.of[mutable.SortedSet[?]]) Apply(emptySetNoOrdering, List(summonOrdering(tpe1)))
                else emptySetNoOrdering).asExpr.asInstanceOf[Expr[T & mutable.Set[t1]]]
              genReadSet(emptySet, x => genReadValForGrowable(tpe1 :: types, isStringified, x, in), tDefault, identity, in).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[collection.Set[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val builderNoOrdering = scalaCollectionBuilder(tpe, tpe1)
              val builder =
                (if (tpe <:< TypeRepr.of[collection.SortedSet[?]]) Apply(builderNoOrdering, List(summonOrdering(tpe1)))
                else builderNoOrdering).asExpr.asInstanceOf[Expr[mutable.Builder[t1, T & collection.Set[t1]]]]
              genReadSet(builder, b => genReadValForGrowable(tpe1 :: types, isStringified, b, in),
                default.asInstanceOf[Expr[T & collection.Set[t1]]], b => '{ $b.result() }, in).asInstanceOf[Expr[T]]
        } else if (isNonEmptyList(tpe)) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val tDefault = default.asInstanceOf[Expr[::[t1]]]
              '{
                if ($in.isNextToken('[')) {
                  if ($in.isNextToken(']')) {
                    if ($tDefault != null) $tDefault
                    else $in.decodeError("expected non-empty JSON array")
                  } else {
                    $in.rollbackToken()
                    val x = new mutable.ListBuffer[t1]
                    while ({
                      ${genReadValForGrowable(tpe1 :: types, isStringified, 'x, in)}
                      $in.isNextToken(',')
                    }) ()
                    if ($in.isCurrentToken(']')) x.toList.asInstanceOf[::[t1]]
                    else $in.arrayEndOrCommaError()
                  }
                } else {
                  if ($tDefault != null) ${genReadNullOrTokenError(tDefault, Expr('['.toByte), in)}
                  else $in.decodeError("expected non-empty JSON array")
                }
              }.asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[List[?]] || tpe.typeSymbol == TypeRepr.of[Seq[?]].typeSymbol) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              genReadCollection('{ new mutable.ListBuffer[t1] }, x => genReadValForGrowable(tpe1 :: types, isStringified, x, in),
                default, x => '{ $x.toList }, in).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[mutable.ListBuffer[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val tDefault = default.asInstanceOf[Expr[mutable.ListBuffer[t1]]]
              genReadCollection('{ new mutable.ListBuffer[t1] }, x => genReadValForGrowable(tpe1 :: types, isStringified, x, in), tDefault, identity, in).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[Vector[?]] || tpe.typeSymbol == TypeRepr.of[IndexedSeq[?]].typeSymbol) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              genReadCollection('{ immutable.Vector.newBuilder[t1] }, x => genReadValForGrowable(tpe1 :: types, isStringified, x, in),
                default, x => '{ $x.result() }, in).asInstanceOf[Expr[T]]
        } else if (tpe <:< TypeRepr.of[mutable.Iterable[?] & mutable.Growable[?]]) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val emptyCollectionNoArgs = scalaCollectionEmpty(tpe, tpe1)
              val emptyCollection =
                (if (tpe <:< TypeRepr.of[mutable.UnrolledBuffer[?]]) {
                  Apply(emptyCollectionNoArgs, List(summonClassTag(tpe1)))
                } else if (tpe <:< TypeRepr.of[mutable.PriorityQueue[?]]) {
                  Apply(emptyCollectionNoArgs, List(summonOrdering(tpe1)))
                } else emptyCollectionNoArgs).asExpr.asInstanceOf[Expr[T & mutable.Growable[t1]]]
              genReadCollection(emptyCollection, x => genReadValForGrowable(tpe1 :: types, isStringified, x, in), default, identity, in).asInstanceOf[Expr[T]]
        } else if (tpe <:< iterableOfWildcardTpe || tpe <:< iteratorOfWildcardTpe) withDecoderFor(methodKey, default, in) { (in, default) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              genReadCollection(scalaCollectionBuilder(tpe, tpe1).asExpr.asInstanceOf[Expr[mutable.Builder[t1, T]]],
                x => genReadValForGrowable(tpe1 :: types, isStringified, x, in), default, x => '{ $x.result() }, in)
        } else cannotFindValueCodecError(tpe)
      } else if (tpe <:< TypeRepr.of[Enumeration#Value] &&
          checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default, in) { (in, default) =>
        if (cfg.useScalaEnumValueId) {
          if (isStringified) '{
            if ($in.isNextToken('"')) {
              $in.rollbackToken()
              val i = $in.readStringAsInt()
              val x = ${genScala2EnumerationLookup[T & Enumeration#Value](tpe, 'i.asTerm :: Nil)}
              if (x == null) $in.enumValueError(i.toString)
              x
            } else $in.readNullOrTokenError($default, '"')
          } else '{
            val t = $in.nextToken()
            if ((t >= '0' && t <= '9') || t == '-') {
              $in.rollbackToken()
              val i = $in.readInt()
              val x = ${genScala2EnumerationLookup[T & Enumeration#Value](tpe, 'i.asTerm :: Nil)}
              if (x == null) $in.decodeError("illegal enum value " + i)
              x
            } else $in.readNullOrError($default, "expected digit")
          }
        } else '{
          if ($in.isNextToken('"')) {
            $in.rollbackToken()
            val l = $in.readStringAsCharBuf()
            val x = ${genScala2EnumerationLookup[T & Enumeration#Value](tpe, in.asTerm :: 'l.asTerm :: Nil)}
            if (x == null) $in.enumValueError(l)
            x
          } else $in.readNullOrTokenError($default, '"')
        }
      } else if (isJavaEnum(tpe) &&
          checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default, in) { (in, default) =>
        '{
          if ($in.isNextToken('"')) {
            $in.rollbackToken()
            val l = $in.readStringAsCharBuf()
            ${genReadJavaEnumValue(getJavaEnumInfo(tpe), '{ $in.enumValueError(l) }, in, 'l) }
          } else $in.readNullOrTokenError($default, '"')
        }
      } else if (isNamedTuple(tpe)) withDecoderFor(methodKey, default, in) { (in, default) =>
        genReadNonAbstractScalaClass(getNamedTupleInfo(tpe), types, useDiscriminator, in, default)
      } else if (isTuple(tpe)) withDecoderFor(methodKey, default, in) { (in, default) =>
        var tTpe = tpe
        val tTypeArgs =
          if (isGenericTuple(tpe)) {
            val typeArgs = genericTupleTypeArgs(tpe)
            tTpe = normalizeGenericTuple(typeArgs)
            typeArgs
          } else typeArgs(tpe)
        var i = 0
        val valDefs = tTypeArgs.map { fTpe =>
          fTpe.asType match
            case '[ft] =>
              i += 1
              val allTypes = fTpe :: types
              val readVal = genReadVal(allTypes, genNullValue[ft](allTypes), isStringified, false, in)
              val rhs =
                if (i == 1) readVal
                else '{
                  if ($in.isNextToken(',')) $readVal
                  else $in.commaError()
                }
              val sym = symbol(s"_$i", fTpe)
              ValDef(sym, new Some(rhs.asTerm.changeOwner(sym)))
        }
        val size = i
        val readCreateBlock = Block(valDefs, '{
          if ($in.isNextToken(']')) ${
            if (size == 0) Expr(EmptyTuple)
            else if (size > 22) {
              val arraySym = symbol("xs", arrayOfAnyTpe)
              val arrayRef = Ref(arraySym)
              val arrayValDef = ValDef(arraySym, new Some(Apply(newArrayOfAny, List(Literal(IntConstant(size))))))
              val assignments = valDefs.map {
                val arrayUpdate = Select(arrayRef, defn.Array_update)
                var i = -1
                valDef =>
                  i += 1
                  Apply(arrayUpdate, List(Literal(IntConstant(i)), Ref(valDef.symbol)))
              }
              val block = Block(arrayValDef :: assignments, arrayRef)
              val iArray = TypeApply(Select(block, asInstanceOfMethod), List(Inferred(iArrayOfAnyRefTpe)))
              TypeApply(Select(Apply(fromIArrayMethod, List(iArray)), asInstanceOfMethod), List(Inferred(tTpe))).asExpr
            } else {
              val constructorNoTypes = Select(New(Inferred(tTpe)), tTpe.typeSymbol.primaryConstructor)
              Apply(TypeApply(constructorNoTypes, tTypeArgs.map(Inferred(_))), valDefs.map(x => Ref(x.symbol))).asExpr
            }
          } else $in.arrayEndError()
        }.asTerm.changeOwner(Symbol.spliceOwner)).asExpr
        '{
          if ($in.isNextToken('[')) $readCreateBlock
          else $in.readNullOrTokenError($default, '[')
        }.asInstanceOf[Expr[T]]
      } else if (isEnumOrModuleValue(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default, in) { (in, default) =>
        '{
          if ($in.isNextToken('{')) {
            $in.rollbackToken()
            $in.skip()
            ${enumOrModuleValueRef(tpe).asExpr}
          } else $in.readNullOrTokenError($default, '{')
        }.asInstanceOf[Expr[T]]
      } else if (isSealedClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) withDecoderMethodFor(methodKey, default, in) { (in, default, method) =>
        genReadSealedClass(types, in, default, isStringified, method)
      } else if (isNonAbstractScalaClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
        // Skip discriminators that are serialized for ADT leaf classes when `alwaysEmitDiscriminator` is turned on
        val useDiscr = useDiscriminator || cfg.alwaysEmitDiscriminator && hasSealedParent(tpe)
        withDecoderFor(new DecoderMethodKey(tpe, false, useDiscr), default, in) { (in, default) =>
          genReadNonAbstractScalaClass(getClassInfo(tpe), types, useDiscr, in, default)
        }
      } else if (isDecimal64(tpe)) {
        genReadNumber(isStringified, in)('{ Decimal64.fromUnderlying($in.readStringAsDecimal64()).asInstanceOf[T] },
          '{ Decimal64.fromUnderlying($in.readDecimal64()).asInstanceOf[T] })
      } else if (isTypeRef(tpe)) {
        val sTpe = typeRefDealias(tpe)
        sTpe.asType match
          case '[s] =>
            val newDefault = '{ $default.asInstanceOf[s] }.asInstanceOf[Expr[s]]
            '{ ${genReadVal[s](sTpe :: types.tail, newDefault, isStringified, useDiscriminator, in)}.asInstanceOf[T] }
      } else if (isConstType(tpe)) genReadConstType(tpe, isStringified, in)
      else cannotFindValueCodecError(tpe)
    }
  }.asInstanceOf[Expr[T]]

  private def genWriteNonAbstractScalaClass[T: Type](x: Expr[T], typeInfo: ParametrizedTypeInfo, types: List[TypeRepr],
                                                     optDiscriminator: Option[WriteDiscriminator],
                                                     out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    val tpe = types.head
    if (cfg.encodingOnly && optDiscriminator.isDefined) { // otherwise collisions are checked by decoders
      checkFieldNameCollisions(tpe, typeInfo.fields.map(_.mappedName) :+ optDiscriminator.get.fieldName)
    }
    val (valDefs, valRef) =
      typeInfo match
        case namedTupleInfo: NamedTupleInfo =>
          val sym = symbol("t", namedTupleInfo.tupleTpe)
          val valDef = ValDef(sym, new Some(Apply(TypeApply(toTupleMethod, tpe.typeArgs.map(Inferred(_))), List(x.asTerm))))
          (List(valDef), Ref(sym))
        case _ => (Nil, x.asTerm)
    lazy val productElement = Select.unique(valRef, "productElement")
    // Default values of transient fields are used as arguments for dependent default values to be consistent with decoding
    val defaultValues =
      if (cfg.transientDefault && typeInfo.paramLists.exists(_.exists(_.defaultValue.isDefined))) {
        genDefaultValues(typeInfo.paramLists, genParamValues(typeInfo.paramLists, tpe, null, (fieldInfo, _) => Select(valRef, fieldInfo.getterOrField)))
      } else null
    var writeFields = typeInfo.fields.map { fieldInfo =>
      val fDefault =
        if (defaultValues eq null) None
        else defaultValues(fieldInfo.nonTransientFieldIndex)
      val fTpe = fieldInfo.resolvedTpe
      val allTypes = fTpe :: types
      val isStringified = fieldInfo.isStringified
      val getter = {
        typeInfo match
          case namedTupleInfo: NamedTupleInfo =>
            val i = fieldInfo.nonTransientFieldIndex
            if (namedTupleInfo.isGeneric) {
              TypeApply(Select(Apply(productElement, List(Literal(IntConstant(i)))), asInstanceOfMethod), List(Inferred(fTpe)))
            } else Select.unique(valRef, s"_${i + 1}")
          case _ => Select(valRef, fieldInfo.getterOrField)
      }.asExpr
      (fTpe.asType match { case '[ft] =>
        fDefault match {
          case Some(d) =>
            if (isNullable(opaqueDealias(fTpe))) '{ // empty values differ from `null` that is used for missing fields
              val v = ${getter.asInstanceOf[Expr[ft]]}
              if (${
                val isNonDefault = nonNullArrayType(fTpe) match
                  case Some(tpe1) => tpe1.asType match
                    case '[t1] =>
                      val da = '{ ${d.asExpr.asInstanceOf[Expr[ft]]}.asInstanceOf[t1] }
                      '{ !${withEqualsFor(new EqualsMethodKey(tpe1), '{ v.asInstanceOf[t1] }, da)((x1, x2) => genArrayEquals(tpe1, x1, x2))} }
                  case _ => '{ v != ${d.asExpr.asInstanceOf[Expr[ft]]} }
                if (cfg.transientNull) '{ (v != null) && $isNonDefault }
                else isNonDefault
              }) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${
                  if (cfg.transientNull) genWriteNonNullVal('v, allTypes, fieldInfo.isStringified, out)
                  else genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)
                }
              }
            } else if (optValueType(fTpe).isDefined) {
              val tpe1 = optValueType(fTpe).get
              tpe1.asType match
                case '[t1] =>
                  if (cfg.transientNone) '{
                    val v = ${getter.asInstanceOf[Expr[ft]]}.asInstanceOf[Opt[t1]]
                    if (v.isDefined && ${genOptNotEquals(allTypes, 'v, '{ ${d.asExpr.asInstanceOf[Expr[ft]]}.asInstanceOf[Opt[t1]] })}) {
                      ${genWriteConstantKey(fieldInfo.mappedName, out)}
                      ${genWriteDefinedOpt('v, tpe1, allTypes, fieldInfo.isStringified, out)}
                    }
                  } else '{
                    val v = ${getter.asInstanceOf[Expr[ft]]}.asInstanceOf[Opt[t1]]
                    if (${genOptNotEquals(allTypes, 'v, '{ ${d.asExpr.asInstanceOf[Expr[ft]]}.asInstanceOf[Opt[t1]] })}) {
                      ${genWriteConstantKey(fieldInfo.mappedName, out)}
                      ${genWriteVal('{ v.asInstanceOf[ft] }, allTypes, fieldInfo.isStringified, None, out)}
                    }
                  }
            } else if (cfg.transientEmpty && fTpe <:< iterableOfWildcardTpe) '{
              val v = ${getter.asInstanceOf[Expr[ft & Iterable[?]]]}
              if (!v.isEmpty && v != ${d.asExpr.asInstanceOf[Expr[ft]]}) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientEmpty && fTpe <:< iteratorOfWildcardTpe) '{
              val v = ${getter.asInstanceOf[Expr[ft & Iterator[?]]]}
              if (v.hasNext && v != ${d.asExpr.asInstanceOf[Expr[ft]]}) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientNone && isOpaque(fTpe) && isOption(fTpe, types)) '{ // opaque subtypes of `Option` use their own codecs
              val v = ${getter.asInstanceOf[Expr[ft]]}
              if ((v.asInstanceOf[AnyRef] ne None) && v != ${d.asExpr.asInstanceOf[Expr[ft]]}) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientNone && isOption(fTpe, types)) {
              val tpe1 = typeArg1(fTpe)
              tpe1.asType match
                case '[t1] => '{
                  val v = ${getter.asInstanceOf[Expr[Option[t1]]]}
                  if ((v ne None) && v != ${d.asExpr.asInstanceOf[Expr[ft]]}) {
                    ${genWriteConstantKey(fieldInfo.mappedName, out)}
                    ${genWriteVal('{v.get}, tpe1 :: allTypes, fieldInfo.isStringified, None, out)}
                  }
                }
            } else if (fTpe <:< arrayOfWildcardTpe) {
              def cond(v: Expr[Array[?]])(using Quotes): Expr[Boolean] =
                val da = d.asExpr.asInstanceOf[Expr[Array[?]]]
                val methodKey = new EqualsMethodKey(fTpe)
                if (cfg.transientEmpty) '{ $v.length != 0 && !${withEqualsFor(methodKey, v, da)((x1, x2) => genArrayEquals(fTpe, x1, x2))} }
                else '{ !${withEqualsFor(methodKey, v, da)((x1, x2) => genArrayEquals(fTpe, x1, x2))} }

              '{
                val v = ${getter.asInstanceOf[Expr[ft & Array[?]]]}
                if (${cond('v)}) {
                  ${genWriteConstantKey(fieldInfo.mappedName, out)}
                  ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
                }
              }
            } else if (isIArray(fTpe)) {
              typeArg1(fTpe).asType match
                case '[ft1] => {
                  def cond(v: Expr[IArray[ft1]])(using Quotes): Expr[Boolean] =
                    val da = d.asExpr.asInstanceOf[Expr[IArray[ft1]]]
                    val methodKey = new EqualsMethodKey(fTpe)
                    if (cfg.transientEmpty) '{ $v.length != 0 && !${withEqualsFor(methodKey, v, da)((x1, x2) => genArrayEquals(fTpe, x1, x2))} }
                    else '{ !${withEqualsFor(methodKey, v, da)((x1, x2) => genArrayEquals(fTpe, x1, x2))} }

                  '{
                    val v = ${getter.asInstanceOf[Expr[IArray[ft1]]]}
                    if (${cond('v)}) {
                      ${genWriteConstantKey(fieldInfo.mappedName, out)}
                      ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
                    }
                  }
                }
            } else '{
              val v = ${getter.asInstanceOf[Expr[ft]]}
              if (v != ${d.asExpr.asInstanceOf[Expr[ft]]}) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            }
          case None =>
            if (isNullable(opaqueDealias(fTpe))) { // empty values differ from `null` that is used for missing fields
              if (cfg.transientNull) '{
                val v = ${getter.asInstanceOf[Expr[ft]]}
                if (v != null) {
                  ${genWriteConstantKey(fieldInfo.mappedName, out)}
                  ${genWriteNonNullVal('v, allTypes, fieldInfo.isStringified, out)}
                }
              } else '{
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal(getter.asInstanceOf[Expr[ft]], allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientNone && optValueType(fTpe).isDefined) {
              val tpe1 = optValueType(fTpe).get
              tpe1.asType match
                case '[t1] => '{
                  val v = ${getter.asInstanceOf[Expr[ft]]}.asInstanceOf[Opt[t1]]
                  if (v.isDefined) {
                    ${genWriteConstantKey(fieldInfo.mappedName, out)}
                    ${genWriteDefinedOpt('v, tpe1, allTypes, fieldInfo.isStringified, out)}
                  }
                }
            } else if (cfg.transientEmpty && fTpe <:< iterableOfWildcardTpe) '{
              val v = ${getter.asInstanceOf[Expr[ft & Iterable[?]]]}
              if (!v.isEmpty) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientEmpty && fTpe <:< iteratorOfWildcardTpe) '{
              val v = ${getter.asInstanceOf[Expr[ft & Iterator[?]]]}
              if (v.hasNext) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientNone && isOpaque(fTpe) && isOption(fTpe, types)) '{ // opaque subtypes of `Option` use their own codecs
              val v = ${getter.asInstanceOf[Expr[ft]]}
              if (v.asInstanceOf[AnyRef] ne None) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientNone && isOption(fTpe, types)) {
              val tpe1 = typeArg1(fTpe)
              tpe1.asType match
                case '[tf] => '{
                  val v = ${getter.asInstanceOf[Expr[Option[tf]]]}
                  if (v ne None) {
                    ${genWriteConstantKey(fieldInfo.mappedName, out)}
                    ${genWriteVal('{ v.get }, tpe1 :: allTypes, fieldInfo.isStringified, None, out)}
                  }
                }
            } else if (cfg.transientEmpty && fTpe <:< arrayOfWildcardTpe) '{
              val v = ${getter.asInstanceOf[Expr[ft & Array[?]]]}
              if (v.length != 0) {
                ${genWriteConstantKey(fieldInfo.mappedName, out)}
                ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
              }
            } else if (cfg.transientEmpty && isIArray(fTpe)) {
              typeArg1(fTpe).asType match
                case '[ft1] => '{
                  val v = ${getter.asInstanceOf[Expr[IArray[ft1]]]}
                  if (v.length != 0) {
                    ${genWriteConstantKey(fieldInfo.mappedName, out)}
                    ${genWriteVal('v, allTypes, fieldInfo.isStringified, None, out)}
                  }
                }
            } else '{
              ${genWriteConstantKey(fieldInfo.mappedName, out)}
              ${genWriteVal(getter.asInstanceOf[Expr[ft]], allTypes, fieldInfo.isStringified, None, out)}
            }
        }
      }).asTerm
    }
    if (optDiscriminator.isDefined) writeFields = optDiscriminator.get.write(out).asTerm :: writeFields
    val block = Block('{ $out.writeObjectStart() }.asTerm :: writeFields, '{ $out.writeObjectEnd() }.asTerm)
    (if (valDefs eq Nil) block
    else Block(valDefs, block.changeOwner(Symbol.spliceOwner))).asExpr.asInstanceOf[Expr[Unit]]

  private def getWriteConstType(tpe: TypeRepr, isStringified: Boolean, out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    tpe match
      case ConstantType(StringConstant(v)) => genWriteConstantVal(v, out)
      case ConstantType(BooleanConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(ByteConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(ShortConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(IntConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(LongConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(FloatConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(DoubleConstant(v)) =>
        if (isStringified) '{ $out.writeValAsString(${Expr(v)}) }
        else '{ $out.writeVal(${Expr(v)}) }
      case ConstantType(CharConstant(v)) => '{ $out.writeVal(${Expr(v)}) }
      case _ => cannotFindValueCodecError(tpe)

  // Generates writing of the value that is already checked to be not `null`
  private def genWriteNonNullVal[T: Type](m: Expr[T], types: List[TypeRepr], isStringified: Boolean,
                                          out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    nonNullType(types.head) match
      case Some(tpe1) if findImplicitValueCodec(types.head).isEmpty =>
        tpe1.asType match
          case '[t1] => genWriteVal[t1]('{ $m.asInstanceOf[t1] }, tpe1 :: types.tail, isStringified, None, out)
      case _ => genWriteVal(m, types, isStringified, None, out)

  // Passes the whole value to an implicit codec of `Opt[A]` or its opaque subtype, if any
  private def genWriteDefinedOpt[A: Type](v: Expr[Opt[A]], tpe1: TypeRepr, types: List[TypeRepr], isStringified: Boolean,
                                          out: Expr[JsonWriter])(using Quotes): Expr[Unit] =
    val fTpe = types.head
    if (isOpt(fTpe) && findImplicitValueCodec(fTpe).isEmpty) genWriteVal('{ $v.unsafeGet }, tpe1 :: types, isStringified, None, out)
    else fTpe.asType match { case '[ft] => genWriteVal('{ $v.asInstanceOf[ft] }, types, isStringified, None, out) }

  private def genWriteVal[T: Type](m: Expr[T], types: List[TypeRepr], isStringified: Boolean,
                                   optWriteDiscriminator: Option[WriteDiscriminator],
                                   out: Expr[JsonWriter], isAdtLeaf: Boolean = false)(using Quotes): Expr[Unit] = {
    val tpe = types.head
    val implValueCodec = findImplicitValueCodec(tpe, isAdtLeaf)
    if (implValueCodec.isDefined) '{ ${implValueCodec.get.asInstanceOf[Expr[JsonValueCodec[T]]]}.encodeValue($m, $out) }
    else if (nonNullType(tpe).isDefined) {
      val tpe1 = nonNullType(tpe).get
      val types1 = tpe1 :: types.tail
      if (findImplicitValueCodec(tpe1).isEmpty) checkRecursionInTypes(types1)
      checkEmptyValues(tpe, tpe1, types.tail)
      tpe1.asType match
        case '[t1] =>
          withOptionalEncoderFor(types, isStringified, m, out) { (out, m) =>
            '{
              val x = $m
              if (x == null) $out.writeNull()
              else ${genWriteVal[t1]('{ x.asInstanceOf[t1] }, types1, isStringified, None, out)}
            }
          }
    } else if (isOpt(tpe)) {
      checkRecursionInTypes(types)
      val tpe1 = typeArg1(tpe)
      if (!isSupportedByOpt(tpe1)) unsupportedOptValueError(tpe)
      checkEmptyValues(tpe, tpe1, types.tail)
      tpe1.asType match
        case '[t1] => withOptionalEncoderFor(types, isStringified, m, out) { (out, m) => '{
          val x = $m.asInstanceOf[Opt[t1]]
          if (x.isDefined) ${genWriteVal('{ x.unsafeGet }, tpe1 :: types, isStringified, None, out)}
          else $out.writeNull()
        }}
    } else if (isOpaque(tpe)) {
      val sTpe = opaqueDealias(tpe)
      sTpe.asType match
        case '[s] =>
          genWriteVal[s]('{ $m.asInstanceOf[s] }, sTpe :: types.tail, isStringified, optWriteDiscriminator, out)
    } else if (isLiteralUnion(tpe)) withEncoderFor(new EncoderMethodKey(tpe, isStringified, None), m, out) { (out, x) =>
      if (!isStringLiteralUnion(tpe)) genWriteLiteral(tpe, x, getWriteConstType(_, isStringified, out))
      else if (isEncodingRequiredForUnion(tpe)) '{ $out.writeVal($x.asInstanceOf[String]) }
      else '{ $out.writeNonEscapedAsciiVal($x.asInstanceOf[String]) }
    } else if (isUnion(tpe)) {
      val tpe1 = unionValueType(tpe)
      tpe1.asType match
        case '[t1] => genWriteVal[t1]('{ $m.asInstanceOf[t1] }, tpe1 :: types.tail, isStringified, optWriteDiscriminator, out)
    } else if (tpe =:= stringTpe) '{ $out.writeVal(${m.asInstanceOf[Expr[String]]}) }
    else if (tpe =:= booleanTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Boolean]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Boolean]]}) }
    } else if (tpe =:= byteTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Byte]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Byte]]}) }
    } else if (tpe =:= shortTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Short]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Short]]}) }
    } else if (tpe =:= intTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Int]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Int]]}) }
    } else if (tpe =:= longTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Long]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Long]]}) }
    } else if (tpe =:= floatTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Float]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Float]]}) }
    } else if (tpe =:= doubleTpe) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[Double]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[Double]]}) }
    } else if (tpe =:= charTpe) '{ $out.writeVal(${m.asInstanceOf[Expr[Char]]}) }
    else if (tpe =:= TypeRepr.of[java.lang.Boolean]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Boolean]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Boolean]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Byte]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Byte]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Byte]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Short]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Short]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Short]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Integer]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Integer]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Integer]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Long]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Long]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Long]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Float]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Float]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Float]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Double]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[java.lang.Double]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Double]]}) }
    } else if (tpe =:= TypeRepr.of[java.lang.Character]) {
      '{ $out.writeVal(${m.asInstanceOf[Expr[java.lang.Character]]}) }
    } else if (tpe =:= TypeRepr.of[BigInt]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[BigInt]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[BigInt]]}) }
    } else if (tpe =:= TypeRepr.of[BigDecimal]) {
      if (isStringified) '{ $out.writeValAsString(${m.asInstanceOf[Expr[BigDecimal]]}) }
      else '{ $out.writeVal(${m.asInstanceOf[Expr[BigDecimal]]}) }
    } else if (tpe =:= TypeRepr.of[java.util.UUID]) '{ $out.writeVal(${m.asInstanceOf[Expr[java.util.UUID]]}) }
    else if (tpe =:= TypeRepr.of[Duration]) '{ $out.writeVal(${m.asInstanceOf[Expr[Duration]]}) }
    else if (tpe =:= TypeRepr.of[Instant]) '{ $out.writeVal(${m.asInstanceOf[Expr[Instant]]}) }
    else if (tpe =:= TypeRepr.of[LocalDate]) '{ $out.writeVal(${m.asInstanceOf[Expr[LocalDate]]}) }
    else if (tpe =:= TypeRepr.of[LocalDateTime]) '{ $out.writeVal(${m.asInstanceOf[Expr[LocalDateTime]]}) }
    else if (tpe =:= TypeRepr.of[LocalTime]) '{ $out.writeVal(${m.asInstanceOf[Expr[LocalTime]]}) }
    else if (tpe =:= TypeRepr.of[MonthDay]) '{ $out.writeVal(${m.asInstanceOf[Expr[MonthDay]]}) }
    else if (tpe =:= TypeRepr.of[OffsetDateTime]) '{ $out.writeVal(${m.asInstanceOf[Expr[OffsetDateTime]]}) }
    else if (tpe =:= TypeRepr.of[OffsetTime]) '{ $out.writeVal(${m.asInstanceOf[Expr[OffsetTime]]}) }
    else if (tpe =:= TypeRepr.of[Period]) '{ $out.writeVal(${m.asInstanceOf[Expr[Period]]}) }
    else if (tpe =:= TypeRepr.of[Year]) '{ $out.writeVal(${m.asInstanceOf[Expr[Year]]}) }
    else if (tpe =:= TypeRepr.of[YearMonth]) '{ $out.writeVal(${m.asInstanceOf[Expr[YearMonth]]}) }
    else if (tpe =:= TypeRepr.of[ZonedDateTime]) '{ $out.writeVal(${m.asInstanceOf[Expr[ZonedDateTime]]}) }
    else if (tpe =:= TypeRepr.of[ZoneId]) '{ $out.writeVal(${m.asInstanceOf[Expr[ZoneId]]}) }
    else if (tpe =:= TypeRepr.of[ZoneOffset]) '{ $out.writeVal(${m.asInstanceOf[Expr[ZoneOffset]]}) }
    else if ({
      checkRecursionInTypes(types)
      isOption(tpe, types.tail)
    }) {
      val tpe1 = typeArg1(tpe)
      tpe1.asType match
        case '[t1] => withOptionalEncoderFor(types, isStringified, m, out) { (out, m) =>
          val x = m.asInstanceOf[Expr[Option[t1]]]
          '{
            if ($x ne None) ${genWriteVal('{ $x.get }, tpe1 :: types, isStringified, None, out)}
            else $out.writeNull()
          }
        }
    } else if (isValueClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
      val vTpe = valueClassValueType(tpe)
      val vSym = valueClassValueSymbol(tpe)
      vTpe.asType match
        case '[vt] =>
          genWriteVal(Select(m.asTerm, vSym).asExpr.asInstanceOf[Expr[vt]], vTpe :: types, isStringified, None, out)
    } else {
      val isColl = isCollection(tpe)
      val methodKey = new EncoderMethodKey(tpe, isStringified && isStringifiable(tpe), optWriteDiscriminator)
      if (isColl) {
        if (tpe <:< arrayOfWildcardTpe || isIArray(tpe)  || tpe <:< TypeRepr.of[immutable.ArraySeq[?]]||
          tpe <:< TypeRepr.of[mutable.ArraySeq[?]]) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val types1 = tpe1 :: types

              // Array sequences can be backed by arrays of other types than `Array[t1]` (e.g. `Array[AnyRef]` for ones
              // created by `untagged` factories or by `map` calls), so the underlying array is iterated directly only
              // when it has the expected type, otherwise elements are accessed by indexes of the sequence
              def genWriteArraySeq(tx: Expr[collection.IndexedSeq[t1]], array: Expr[Array[?]]): Expr[Unit] = '{
                $out.writeArrayStart()
                val a = $array
                if (${TypeApply(Select('a.asTerm, isInstanceOfMethod), List(Inferred(AnnotatedType(
                    defn.ArrayClass.typeRef.appliedTo(tpe1), '{ new scala.unchecked }.asTerm)))).asExpr.asInstanceOf[Expr[Boolean]]}) {
                  val xs = a.asInstanceOf[Array[t1]]
                  val l = xs.length
                  var i = 0
                  while (i < l) {
                    ${genWriteVal('{ xs(i) }, types1, isStringified, None, out)}
                    i += 1
                  }
                } else {
                  val l = $tx.length
                  var i = 0
                  while (i < l) {
                    ${genWriteVal('{ $tx(i) }, types1, isStringified, None, out)}
                    i += 1
                  }
                }
                $out.writeArrayEnd()
              }

              if (tpe <:< TypeRepr.of[immutable.ArraySeq[?]]) {
                val tx = x.asInstanceOf[Expr[immutable.ArraySeq[t1]]]
                genWriteArraySeq(tx, '{ $tx.unsafeArray })
              } else if (tpe <:< TypeRepr.of[mutable.ArraySeq[?]]) {
                val tx = x.asInstanceOf[Expr[mutable.ArraySeq[t1]]]
                genWriteArraySeq(tx, '{ $tx.array })
              } else if (isIArray(tpe) && !isStoredAsPrimitive(tpe1)) {
                val tx = x.asInstanceOf[Expr[IArray[t1]]]
                '{
                  $out.writeArrayStart()
                  val l = $tx.length
                  var i = 0
                  while (i < l) {
                    ${genWriteVal('{ $tx(i) }, types1, isStringified, None, out)}
                    i += 1
                  }
                  $out.writeArrayEnd()
                }
              } else {
                val tx =
                  if (isIArray(tpe)) '{ $x.asInstanceOf[Array[t1]] }
                  else x.asInstanceOf[Expr[Array[t1]]]
                '{
                  $out.writeArrayStart()
                  val l = $tx.length
                  var i = 0
                  while (i < l) {
                    ${genWriteVal('{ $tx(i) }, types1, isStringified, None, out)}
                    i += 1
                  }
                  $out.writeArrayEnd()
                }
              }
        } else if (tpe <:< TypeRepr.of[immutable.IntMap[?]] || tpe <:< TypeRepr.of[mutable.LongMap[?]] ||
            tpe <:< TypeRepr.of[immutable.LongMap[?]]) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              def writeVal2(out: Expr[JsonWriter], v: Expr[t1])(using Quotes): Expr[Unit] =
                genWriteVal(v, tpe1 :: types, isStringified, None, out)

              if (tpe <:< TypeRepr.of[immutable.IntMap[?]]) {
                val tx = x.asInstanceOf[Expr[immutable.IntMap[t1]]]
                if (cfg.mapAsArray) {
                  def writeVal1(out: Expr[JsonWriter], k: Expr[Int])(using Quotes): Expr[Unit] =
                    if (isStringified) '{ $out.writeValAsString($k) }
                    else '{ $out.writeVal($k) }

                  genWriteMapAsArrayScala(tx, writeVal1, writeVal2, out)
                } else genWriteMapScala(tx, (out, k) => '{ $out.writeKey($k) }, writeVal2, out)
              } else {
                val tx = x.asInstanceOf[Expr[collection.Map[Long, t1]]]
                if (cfg.mapAsArray) {
                  def writeVal1(out: Expr[JsonWriter], k: Expr[Long])(using Quotes): Expr[Unit] =
                    if (isStringified) '{ $out.writeValAsString($k) }
                    else '{ $out.writeVal($k) }

                  genWriteMapAsArrayScala(tx, writeVal1, writeVal2, out)
                } else genWriteMapScala(tx, (out, k) => '{ $out.writeKey($k) }, writeVal2, out)
              }
        } else if (tpe <:< TypeRepr.of[collection.Map[?, ?]] ||
            tpe <:< TypeRepr.of[mutable.CollisionProofHashMap[?, ?]]) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          val tpe2 = typeArg2(tpe)
          tpe1.asType match { case '[t1] =>
            tpe2.asType match { case '[t2] =>
              def writeVal2(out: Expr[JsonWriter], v: Expr[t2])(using Quotes): Expr[Unit] =
                genWriteVal(v, tpe2 :: types, isStringified, None, out)

              val tx = x.asInstanceOf[Expr[collection.Map[t1, t2]]]
              val types1 = tpe1 :: types
              if (cfg.mapAsArray) {
                genWriteMapAsArrayScala(tx, (out, k) => genWriteVal(k, types1, isStringified, None, out), writeVal2, out)
              } else genWriteMapScala(tx, (out, k) => genWriteKey(k, types1, out), writeVal2, out)
            }
          }
        } else if (tpe <:< TypeRepr.of[BitSet]) withEncoderFor(methodKey, m, out) { (out, x) =>
          genWriteArray(x.asInstanceOf[Expr[BitSet]], (out, x1) => {
            if (isStringified) '{ $out.writeValAsString($x1) }
            else '{ $out.writeVal($x1) }
          }, out)
        } else if (tpe <:< TypeRepr.of[List[?]]) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val tx = x.asInstanceOf[Expr[List[t1]]]
              '{
                $out.writeArrayStart()
                val n = Nil
                var l = $tx
                while (l ne n) {
                  ${genWriteVal('{ l.head }, tpe1 :: types, isStringified, None, out)}
                  l = l.tail
                }
                $out.writeArrayEnd()
              }
        } else if (tpe <:< TypeRepr.of[IndexedSeq[?]]) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              val tx = x.asInstanceOf[Expr[IndexedSeq[t1]]]
              val types1 = tpe1 :: types
              '{
                $out.writeArrayStart()
                val l = $tx.length
                if (l <= 32) {
                  var i = 0
                  while (i < l) {
                    ${genWriteVal('{ $tx(i) }, types1, isStringified, None, out)}
                    i += 1
                  }
                } else $tx.foreach { x =>
                  val _ = $genCodec // see `addLocalMethod`
                  ${genWriteVal('x, types1, isStringified, None, out)}
                }
                $out.writeArrayEnd()
              }
        } else if (tpe <:< iterableOfWildcardTpe) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case '[t1] =>
              genWriteArray(x.asInstanceOf[Expr[Iterable[t1]]],
                (out, x1) => genWriteVal(x1, tpe1 :: types, isStringified, None, out), out)
        } else if (tpe <:< iteratorOfWildcardTpe) withEncoderFor(methodKey, m, out) { (out, x) =>
          val tpe1 = typeArg1(tpe)
          tpe1.asType match
            case'[t1] =>
              genWriteArray2(x.asInstanceOf[Expr[Iterator[t1]]],
                (out, x1) => genWriteVal(x1, tpe1 :: types, isStringified, None, out), out)
        } else cannotFindValueCodecError(tpe)
      } else if (tpe <:< TypeRepr.of[Enumeration#Value] &&
          checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m, out) { (out, x) =>
        val tx = x.asInstanceOf[Expr[Enumeration#Value]]
        if (cfg.useScalaEnumValueId) {
          if (isStringified) '{ $out.writeValAsString($tx.id) }
          else '{ $out.writeVal($tx.id) }
        } else genWriteScala2EnumerationName(tpe, tx, genWriteConstantVal(_, out), s => '{ $out.writeVal($s) })
      } else if (isJavaEnum(tpe) &&
          checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m, out) { (out, x) =>
        val enumInfo = getJavaEnumInfo(tpe)
        val tx = x.asInstanceOf[Expr[java.lang.Enum[?]]]
        genWriteJavaEnumName(tpe, tx, genWriteConstantVal(_, out), {
          if (enumInfo.hasTransformed) '{ $out.encodeError("illegal enum value: " + $tx) }
          else if (enumInfo.doEncoding) '{ $out.writeVal($tx.name) }
          else '{ $out.writeNonEscapedAsciiVal($tx.name) }
        })
      } else if (isNamedTuple(tpe)) withEncoderFor(methodKey, m, out) { (out, x) =>
        genWriteNonAbstractScalaClass(x, getNamedTupleInfo(tpe), types, optWriteDiscriminator, out)
      } else if (isTuple(tpe)) withEncoderFor(methodKey, m, out) { (out, x) =>
        var tTpe = tpe
        val tTypeArgs =
          if (isGenericTuple(tpe)) {
            val typeArgs = genericTupleTypeArgs(tpe)
            tTpe = normalizeGenericTuple(typeArgs)
            typeArgs
          } else typeArgs(tpe)
        val writeFields = tTypeArgs.map {
          val xTerm = TypeApply(Select(x.asTerm, asInstanceOfMethod), List(Inferred(tTpe)))
          lazy val productElement = Select.unique(xTerm, "productElement")
          val isGeneric = tTypeArgs.size > 22
          var i = 0
          fTpe =>
            i += 1
            fTpe.asType match
              case '[ft] =>
                val getter =
                  (if (isGeneric) {
                    TypeApply(Select(Apply(productElement, List(Literal(IntConstant(i - 1)))), asInstanceOfMethod), List(Inferred(fTpe)))
                  } else Select.unique(xTerm, s"_$i")).asExpr.asInstanceOf[Expr[ft]]
                genWriteVal(getter, fTpe :: types, isStringified, None, out).asTerm
        }
        Block('{ $out.writeArrayStart() }.asTerm :: writeFields, '{ $out.writeArrayEnd() }.asTerm).asExpr.asInstanceOf[Expr[Unit]]
      } else if (isEnumOrModuleValue(tpe) && !(cfg.alwaysEmitDiscriminator && hasSealedParent(tpe)) &&
          checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m, out) { (out, _) =>
        '{
          $out.writeObjectStart()
          ${optWriteDiscriminator.fold('{})(_.write(out))}
          $out.writeObjectEnd()
        }
      } else if ((isSealedClass(tpe) || (cfg.alwaysEmitDiscriminator && hasSealedParent(tpe))) &&
          checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m, out) { (out, x) =>
        def genWriteLeafClass(subTpe: TypeRepr, discriminator: Option[WriteDiscriminator], vx: Term): Expr[Unit] =
          subTpe.asType match
            case '[st] =>
              val vxExpr = vx.asExpr.asInstanceOf[Expr[st]]
              if (subTpe =:= tpe) {
                genWriteNonAbstractScalaClass(vxExpr, getClassInfo(tpe), types, discriminator, out)
              } else genWriteVal(vxExpr, subTpe :: types, isStringified, discriminator, out, isAdtLeaf = true)

        val leafClasses = adtLeafClasses(tpe)
        val writeSubclasses = cfg.discriminatorFieldName.fold {
          leafClasses.map { subTpe =>
            if (!cfg.circeLikeObjectEncoding && isEnumOrModuleValue(subTpe)) {
              CaseDef(Typed(x.asTerm, Inferred(subTpe)), None,
                genWriteConstantVal(discriminatorValue(subTpe), out).asTerm)
            } else {
              val vxSym = Symbol.newBind(Symbol.spliceOwner, "vx", Flags.EmptyFlags, subTpe)
              CaseDef(Bind(vxSym, Typed(Wildcard(), Inferred(subTpe))), None, '{
                $out.writeObjectStart()
                ${genWriteConstantKey(discriminatorValue(subTpe), out)}
                ${genWriteLeafClass(subTpe, None, Ref(vxSym))}
                $out.writeObjectEnd()
              }.asTerm)
            }
          }
        } { discrFieldName =>
          leafClasses.map { subTpe =>
            val vxSym = Symbol.newBind(Symbol.spliceOwner, "vx", Flags.EmptyFlags, subTpe)
            val writeDiscriminator = WriteDiscriminator(discrFieldName, discriminatorValue(subTpe))
            CaseDef(Bind(vxSym, Typed(Wildcard(), Inferred(subTpe))), None,
              genWriteLeafClass(subTpe, new Some(writeDiscriminator), Ref(vxSym)).asTerm)
          }
        }
        Match('{$x: @scala.unchecked}.asTerm, writeSubclasses.toList).asExpr.asInstanceOf[Expr[Unit]]
      } else if (isNonAbstractScalaClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m, out) { (out, x) =>
        genWriteNonAbstractScalaClass(x, getClassInfo(tpe), types, optWriteDiscriminator, out)
      } else if (isConstType(tpe)) getWriteConstType(tpe, isStringified, out)
      else if (isDecimal64(tpe)) {
        if (isStringified) '{ $out.writeDecimal64ValAsString(${ genDecimal64Bits(m) }) }
        else '{ $out.writeDecimal64Val(${ genDecimal64Bits(m) }) }
      } else if (isTypeRef(tpe)) {
        val sTpe = typeRefDealias(tpe)
        sTpe.asType match
          case '[s] =>
            genWriteVal[s]('{ $m.asInstanceOf[s] }, sTpe :: types.tail, isStringified, optWriteDiscriminator, out)
      } else cannotFindValueCodecError(tpe)
    }
  }.asInstanceOf[Expr[Unit]]

  private def isEncodingRequired(s: String): Boolean =
    val len = s.length
    var i = 0
    while (i < len && JsonWriter.isNonEscapedAscii(s.charAt(i))) i += 1
    i != len

  private def groupByOrdered[A, K](xs: collection.Seq[A])(f: A => K): collection.Seq[(K, collection.Seq[A])] =
    xs.foldLeft(new mutable.LinkedHashMap[K, ArrayBuffer[A]]) { (m, x) =>
      m.getOrElseUpdate(f(x), new ArrayBuffer[A]).addOne(x)
      m
    }.toArray

  private def duplicated[A](xs: collection.Seq[A]): collection.Seq[A] = xs.filter {
    val seen = new mutable.HashSet[A]
    x => !seen.add(x)
  }

  def make[A: Type](using Quotes): Expr[JsonValueCodec[A]] = {
    val rootTpe = TypeRepr.of[A].dealias
    rootTpeOpt = new Some(rootTpe)
    nonNullRootTpe = nonNullType(rootTpe)
    val types = rootTpe :: Nil
    val codecDef = '{ // FIXME: generate a type class instance using `ClassDef.apply` and `Symbol.newClass` calls after graduating from experimental API: https://www.scala-lang.org/blog/2022/06/21/scala-3.1.3-released.html
      new JsonValueCodec[A] {
        @inline
        def nullValue: A = ${
          if (cfg.encodingOnly) '{ ??? }
          else genNullValue[A](types)
        }

        @inline
        def decodeValue(in: JsonReader, default: A): A = ${
          if (cfg.encodingOnly) '{ ??? }
          else withLocalDefs(genReadVal(types, 'default, cfg.isStringified, false, 'in))
        }

        @inline
        def encodeValue(x: A, out: JsonWriter): Unit = ${
          if (cfg.decodingOnly) '{ ??? }
          else withLocalDefs(genWriteVal('x, types, cfg.isStringified, None, 'out))
        }
      }
    }.asTerm
    // Elements are assigned one by one, because their initial values can refer to previous elements
    val extraFieldsInit =
      if (extraFields.isEmpty) Nil
      else {
        ValDef(extraFieldsSym, new Some('{ new Array[AnyRef](${Expr(extraFields.size)}).asInstanceOf[IArray[AnyRef]] }.asTerm)) ::
          extraFields.toList.zipWithIndex.map((x, i) => '{ $extraFieldsRef(${Expr(i)}) = ${x.asExpr}.asInstanceOf[AnyRef] }.asTerm)
      }
    val codec = Block(defs.toList ::: extraFieldsInit, codecDef).asExpr.asInstanceOf[Expr[JsonValueCodec[A]]]
    if (// FIXME: uncomment after graduating from experimental API: CompilationInfo.XmacroSettings.contains("print-codecs") ||
    {
      Implicits.search(TypeRepr.of[CodecMakerConfig.PrintCodec]) match
        case s: ImplicitSearchSuccess => true
        case _ => false
    }) report.info(s"Generated JSON codec for type '${rootTpe.show}':\n${codec.show}", Position.ofMacroExpansion)
    codec
  }
}
