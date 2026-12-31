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
import com.github.plokhotnyuk.jsoniter_scala.core._
import scala.annotation.{StaticAnnotation, tailrec}
import scala.annotation.meta.field
import scala.collection.{BitSet, immutable, mutable}
import scala.collection.mutable.ArrayBuffer
import scala.language.experimental.macros
import scala.reflect.NameTransformer
import scala.reflect.macros.blackbox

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
  * @param transientNone          turns on skipping serialization of fields with `None` values (`true` by default)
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
  *                               distinguishing of `null` and missing fields with `Option[Option[_]]` values (`false`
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
  *                                missing fields as `None`, for `Option[Option[_]]` values when `skipNestedOptionValues`
  *                                is turned on, otherwise both are parsed as `None` (`true` by default)
  * @param deriveNestedClasses    turns on derivation of codecs for nested classes, objects, ADTs, and enums, otherwise
  *                               they require implicit codecs like with circe's semi-automatic derivation, and map keys
  *                               of value classes (including inlined one-value classes) and enums require custom key
  *                               codecs, or value codecs when `mapAsArray` is turned on; options, tuples, recursive
  *                               references to the derived type, and cases of derived ADTs are still derived, ignoring
  *                               implicit codecs of leaf classes when the discriminator field is used; recursion across
  *                               implicit codecs is not checked by `allowRecursiveTypes` (`true` by default)
  */
class CodecMakerConfig private (
    val fieldNameMapper: PartialFunction[String, String],
    val javaEnumValueNameMapper: PartialFunction[String, String],
    val adtLeafClassNameMapper: String => String,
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

  private[this] def copy(fieldNameMapper: PartialFunction[String, String] = fieldNameMapper,
                         javaEnumValueNameMapper: PartialFunction[String, String] = javaEnumValueNameMapper,
                         adtLeafClassNameMapper: String => String = adtLeafClassNameMapper,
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
  useDefaultForNullOrEmpty = true,
  allowNullForCollections = true,
  allowStringifiedNumbers = false,
  allowDecimalNotationForIntegers = false,
  distinguishNullAndMissingNestedOptions = true,
  deriveNestedClasses = true) {

  /**
    * Turns on printing of generated codecs during compilation:
    *{{{
    *implicit val printCodec: CodecMakerConfig.PrintCodec = new CodecMakerConfig.PrintCodec {}
    *val codec = JsonCodecMaker.make[MyClass]
    *}}}
    **/
  class PrintCodec
}

/**
  * Macros that derive codecs in compile time, and mappers of names for [[CodecMakerConfig]]:
  * {{{
  * case class Device(id: Int, model: String)
  *
  * case class User(name: String, devices: Seq[Device])
  *
  * implicit val codec: JsonValueCodec[User] = JsonCodecMaker.make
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

  private[this] def enforceCamelOrPascalCase(s: String, toPascal: Boolean): String = {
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

  private[this] def enforceSnakeOrKebabCaseWithSeparatedNonAlphabetic(s: String, separator: Char): String = {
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

  private[this] def enforceSnakeOrKebabCaseWithJoinedNonAphabetic(s: String, separator: Char): String = {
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
    fullClassName.substring(Math.max(fullClassName.lastIndexOf('.') + 1, 0))

  /**
    * Derives a JSON value codec for type `A`.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  def make[A]: JsonValueCodec[A] = macro Impl.makeWithDefaultConfig[A]

  /**
    * Derives a JSON value codec for type `A`, like `make` with the `CodecMakerConfig.withDiscriminatorFieldName(None)`
    * configuration.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  def makeWithoutDiscriminator[A]: JsonValueCodec[A] = macro Impl.makeWithoutDiscriminator[A]

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true)` configuration.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  def makeWithRequiredCollectionFields[A]: JsonValueCodec[A] = macro Impl.makeWithRequiredCollectionFields[A]

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true).withDiscriminatorFieldName(Some("name"))`
    * configuration.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  def makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[A]: JsonValueCodec[A] = macro Impl.makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[A]

  /**
   * Derives a JSON value codec for type `A`, like `make` with the
   * `CodecMakerConfig.withTransientDefault(false).withRequireDefaultFields(true)` configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  def makeWithRequiredDefaultFields[A]: JsonValueCodec[A] = macro Impl.makeWithRequiredDefaultFields[A]

  /**
   * Derives a JSON value codec for type `A`, like `make` with the `CodecMakerConfig.withSkipNestedOptionValues(true)`
   * configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  def makeWithSkipNestedOptionValues[A]: JsonValueCodec[A] = macro Impl.makeWithSkipNestedOptionValues[A]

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
  def makeCirceLike[A]: JsonValueCodec[A] = macro Impl.makeCirceLike[A]

  /**
    * Derives a JSON value codec for type `A`, like `make` with the
    * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withTransientNone(false).withDiscriminatorFieldName(None).withAdtLeafClassNameMapper(x => enforce_snake_case(simpleClassName(x))).withFieldNameMapper(enforce_snake_case).withJavaEnumValueNameMapper(enforce_snake_case).withCirceLikeObjectEncoding(true).withRequireCollectionFields(true).withRequireDefaultFields(true).withCheckFieldDuplication(false).withSkipNestedOptionValues(true).withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false).withAllowStringifiedNumbers(true).withAllowDecimalNotationForIntegers(true).withDistinguishNullAndMissingNestedOptions(false)`
    * configuration, with the same differences from circe and the same slower parsing of integer values as
    * `makeCirceLike`.
    *
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  def makeCirceLikeSnakeCased[A]: JsonValueCodec[A] = macro Impl.makeCirceLikeSnakeCased[A]

  /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true)`
   * configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  def makeOpenapiLike[A]: JsonValueCodec[A] = macro Impl.makeOpenapiLike1[A]

  /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true).withRequireDiscriminatorFirst(false)`
   * configuration and the given discriminator field name.
   *
   * @tparam A the type to encode and decode
   * @param discriminatorFieldName the name of the discriminator field
   * @return the derived codec
   */
  def makeOpenapiLike[A](discriminatorFieldName: String): JsonValueCodec[A] = macro Impl.makeOpenapiLike2[A]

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
  def makeOpenapiLike[A](discriminatorFieldName: String, adtLeafClassNameMapper: PartialFunction[String, String]): JsonValueCodec[A] = macro Impl.makeOpenapiLike3[A]

  /**
   * Derives a JSON value codec for type `A` that matches OpenAPI specifications, like `make` with the
   * `CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withRequireCollectionFields(true).withAllowRecursiveTypes(true).withDiscriminatorFieldName(scala.None)`
   * configuration.
   *
   * @tparam A the type to encode and decode
   * @return the derived codec
   */
  def makeOpenapiLikeWithoutDiscriminator[A]: JsonValueCodec[A] = macro Impl.makeOpenapiLikeWithoutDiscriminator[A]

  /**
    * Derives a JSON value codec for type `A` with the given configuration.
    *
    * @param config the derivation configuration
    * @tparam A the type to encode and decode
    * @return the derived codec
    */
  def make[A](config: CodecMakerConfig): JsonValueCodec[A] = macro Impl.makeWithSpecifiedConfig[A]

  private object Impl {
    def makeWithDefaultConfig[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig)

    def makeWithoutDiscriminator[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withDiscriminatorFieldName(None))

    def makeWithRequiredCollectionFields[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true))

    def makeWithRequiredCollectionFieldsAndNameAsDiscriminatorFieldName[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withRequireCollectionFields(true)
        .withDiscriminatorFieldName(Some("name")))

    def makeWithRequiredDefaultFields[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientDefault(false).withRequireDefaultFields(true))

    def makeWithSkipNestedOptionValues[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withSkipNestedOptionValues(true))

    def makeCirceLike[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withTransientNone(false)
        .withDiscriminatorFieldName(None).withCirceLikeObjectEncoding(true)
        .withRequireCollectionFields(true).withRequireDefaultFields(true).withCheckFieldDuplication(false)
        .withSkipNestedOptionValues(true).withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false)
        .withAllowStringifiedNumbers(true).withAllowDecimalNotationForIntegers(true)
        .withDistinguishNullAndMissingNestedOptions(false))

    def makeOpenapiLike1[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true))

    def makeOpenapiLike2[A: c.WeakTypeTag](c: blackbox.Context)(discriminatorFieldName: c.Expr[String]): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true)
        .withRequireDiscriminatorFirst(false).withDiscriminatorFieldName(Some(c.eval(c.Expr[String](c.untypecheck(discriminatorFieldName.tree.duplicate))))))

    def makeOpenapiLike3[A: c.WeakTypeTag](c: blackbox.Context)(discriminatorFieldName: c.Expr[String],
                                                                adtLeafClassNameMapper: c.Expr[PartialFunction[String, String]]): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true)
        .withRequireDiscriminatorFirst(false).withDiscriminatorFieldName(Some(c.eval(c.Expr[String](c.untypecheck(discriminatorFieldName.tree.duplicate)))))
        .withAdtLeafClassNameMapper(x => c.eval(c.Expr[PartialFunction[String, String]](c.untypecheck(adtLeafClassNameMapper.tree.duplicate))).apply(simpleClassName(x))))

    def makeOpenapiLikeWithoutDiscriminator[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false)
        .withRequireCollectionFields(true).withAllowRecursiveTypes(true).withDiscriminatorFieldName(scala.None))

    def makeCirceLikeSnakeCased[A: c.WeakTypeTag](c: blackbox.Context): c.Expr[JsonValueCodec[A]] =
      make(c)(CodecMakerConfig.withTransientEmpty(false).withTransientDefault(false).withTransientNone(false)
        .withDiscriminatorFieldName(None).withAdtLeafClassNameMapper(x => enforce_snake_case(simpleClassName(x)))
        .withFieldNameMapper(enforce_snake_case).withJavaEnumValueNameMapper(enforce_snake_case)
        .withCirceLikeObjectEncoding(true)
        .withRequireCollectionFields(true).withRequireDefaultFields(true).withCheckFieldDuplication(false)
        .withSkipNestedOptionValues(true).withAllowNullForCollections(false).withUseDefaultForNullOrEmpty(false)
        .withAllowStringifiedNumbers(true).withAllowDecimalNotationForIntegers(true)
        .withDistinguishNullAndMissingNestedOptions(false))

    def makeWithSpecifiedConfig[A: c.WeakTypeTag](c: blackbox.Context)(config: c.Expr[CodecMakerConfig]): c.Expr[JsonValueCodec[A]] =
      make(c) {
        import c.universe._

        def fail(msg: String): Nothing = c.abort(c.enclosingPosition, msg)

        val cfg =
          try c.eval(c.Expr[CodecMakerConfig](c.untypecheck(config.tree.duplicate))) catch { case ex: Throwable =>
            fail(s"Cannot evaluate a parameter of the 'make' macro call for type '${weakTypeOf[A].dealias}'. " +
              "It should not depend on code from the same compilation module where the 'make' macro is called. " +
              "Use a separated submodule of the project to compile all such dependencies before their usage for " +
              s"generation of codecs. Cause:\n$ex")
          }
        if (cfg.requireCollectionFields && cfg.transientEmpty)
          fail("'requireCollectionFields' and 'transientEmpty' cannot be 'true' simultaneously")
        if (cfg.requireDefaultFields && cfg.transientDefault)
          fail("'requireDefaultFields' and 'transientDefault' cannot be 'true' simultaneously")
        if (cfg.circeLikeObjectEncoding && cfg.discriminatorFieldName.isDefined)
          fail("'discriminatorFieldName' should be 'None' when 'circeLikeObjectEncoding' is 'true'")
        if (cfg.alwaysEmitDiscriminator && cfg.discriminatorFieldName.isEmpty)
          fail("'discriminatorFieldName' should not be 'None' when 'alwaysEmitDiscriminator' is 'true'")
        if (cfg.decodingOnly && cfg.encodingOnly)
          fail("'decodingOnly' and 'encodingOnly' cannot be 'true' simultaneously")
        cfg
      }

    private[this] def make[A: c.WeakTypeTag](c: blackbox.Context)(cfg: CodecMakerConfig): c.Expr[JsonValueCodec[A]] = {
      import c.universe._
      import c.internal._

      def fail(msg: String): Nothing = c.abort(c.enclosingPosition, msg)

      def warn(msg: String): Unit = c.warning(c.enclosingPosition, msg)

      def typeArgs(tpe: Type): List[Type] = tpe.typeArgs.map(_.dealias)

      def typeArg1(tpe: Type): Type = tpe.typeArgs match {
        case typeArg1 :: _ => typeArg1.dealias
        case _ => fail(s"Cannot get 1st type argument in '$tpe'")
      }

      def typeArg2(tpe: Type): Type = tpe.typeArgs match {
        case _ :: typeArg2 :: _ => typeArg2.dealias
        case _ => fail(s"Cannot get 2nd type argument in '$tpe'")
      }

      val tupleSymbols: Set[Symbol] = definitions.TupleClass.seq.toSet

      def isTuple(tpe: Type): Boolean = tupleSymbols(tpe.typeSymbol)

      def decodeName(s: Symbol): String = NameTransformer.decode(s.name.toString)

      def decodeFieldName(s: Symbol): String = NameTransformer.decode(s.name.toString.trim) // trims the local suffix of underlying fields

      def resolveConcreteType(tpe: Type, mtpe: Type): Type = {
        val tpeTypeParams =
          if (tpe.typeSymbol.isClass) tpe.typeSymbol.asClass.typeParams
          else Nil
        if (tpeTypeParams eq Nil) mtpe
        else mtpe.substituteTypes(tpeTypeParams, typeArgs(tpe))
      }

      def isNonAbstractScalaClass(tpe: Type): Boolean =
        tpe.typeSymbol.isClass && !tpe.typeSymbol.isAbstract && !tpe.typeSymbol.isJava

      def isSealedClass(tpe: Type): Boolean = tpe.typeSymbol.isClass && tpe.typeSymbol.asClass.isSealed

      def hasSealedParent(tpe: Type): Boolean = tpe.typeSymbol.isClass && {
        val classSymbol = tpe.typeSymbol.asClass
        classSymbol.isSealed || classSymbol.baseClasses.exists(s => s.isClass && s.asClass.isSealed)
      }

      def isConstType(tpe: Type): Boolean = tpe match {
        case ConstantType(_: Constant) => true
        case _ => false
      }

      def companion(tpe: Type): Symbol = {
        val comp = tpe.typeSymbol.companion
        if (comp.isModule) comp
        else { // Borrowed from Magnolia: https://github.com/softwaremill/magnolia/blob/f21f2aabb49e43b372240e98ec77981662cc570c/core/shared/src/main/scala/magnolia.scala#L123-L155
          val ownerChainOf = (s: Symbol) =>
            Iterator.iterate(s)(_.owner).takeWhile(x => x != NoSymbol).toVector.reverseIterator
          val path = ownerChainOf(tpe.typeSymbol)
            .zipAll(ownerChainOf(enclosingOwner), NoSymbol, NoSymbol)
            .dropWhile { case (x, y) => x == y }
            .takeWhile { case (x, _) => x != NoSymbol }
            .map { case (x, _) => x.name.toTermName }
          if (path.isEmpty) fail(s"Cannot find a companion for $tpe")
          else c.typecheck(path.foldLeft[Tree](Ident(path.next()))(Select(_, _)), silent = true).symbol
        }
      }

      // Uses the prefix of the class type to avoid `this` references to enclosing traits, classes, and objects
      def genModuleRef(tpe: Type, module: Symbol): Tree = tpe match {
        case TypeRef(pre: SingletonType, _, _) => gen.mkAttributedRef(pre, module)
        case SingleType(pre: SingletonType, `module`) => gen.mkAttributedRef(pre, module)
        case _ => Ident(module)
      }

      def genModuleValue(tpe: Type): Tree = genModuleRef(tpe, tpe.typeSymbol.asClass.module)

      def isOption(tpe: Type, types: List[Type]): Boolean =
        tpe <:< typeOf[Option[?]] && (cfg.skipNestedOptionValues || !types.headOption.exists(_ <:< typeOf[Option[?]]))

      def isCollection(tpe: Type): Boolean =
        tpe <:< typeOf[Iterable[?]] || tpe <:< typeOf[Iterator[?]] || tpe <:< typeOf[Array[?]]

      // Codecs of collections, tuples, and Scala enumerations with ids are different for stringified values, so they
      // are generated by separated methods
      def isStringifiable(tpe: Type): Boolean = isCollection(tpe) || isTuple(tpe) ||
        cfg.useScalaEnumValueId && tpe <:< typeOf[Enumeration#Value]

      def isNonEmptyList(tpe: Type): Boolean = tpe <:< typeOf[::[?]]

      def isBoxedPrimitive(tpe: Type): Boolean =
        tpe =:= typeOf[java.lang.Boolean] || tpe =:= typeOf[java.lang.Byte] || tpe =:= typeOf[java.lang.Short] ||
          tpe =:= typeOf[java.lang.Integer] || tpe =:= typeOf[java.lang.Long] || tpe =:= typeOf[java.lang.Float] ||
          tpe =:= typeOf[java.lang.Double] || tpe =:= typeOf[java.lang.Character]

      def isJavaEnum(tpe: Type): Boolean = tpe <:< typeOf[java.lang.Enum[?]]

      def scalaCollectionCompanion(tpe: Type): Tree = {
        def isScalaCollection(s: Symbol) = s.fullName.startsWith("scala.collection.")
        if (isScalaCollection(tpe.typeSymbol) || tpe.baseClasses.exists(isScalaCollection)) Ident(tpe.typeSymbol.companion)
        else fail(s"Unsupported type '$tpe'. Please consider using a custom implicitly accessible codec for it.")
      }

      def enumSymbol(tpe: Type): Symbol = tpe match {
        case TypeRef(SingleType(_, enumSymbol), _, _) => enumSymbol
      }

      val isScala213 = util.Properties.versionNumberString.startsWith("2.13.")

      def isImmutableArraySeq(tpe: Type): Boolean =
        isScala213 && tpe.typeSymbol.fullName == "scala.collection.immutable.ArraySeq"

      def isMutableArraySeq(tpe: Type): Boolean =
        isScala213 && tpe.typeSymbol.fullName == "scala.collection.mutable.ArraySeq"

      def isCollisionProofHashMap(tpe: Type): Boolean =
        isScala213 && tpe.typeSymbol.fullName == "scala.collection.mutable.CollisionProofHashMap"

      def checkRecursionInTypes(types: List[Type]): Unit = if (!cfg.allowRecursiveTypes) {
        val tpe = types.head
        val nestedTypes = types.tail
        val recursiveIdx = nestedTypes.indexOf(tpe)
        if (recursiveIdx >= 0) {
          val recTypes = nestedTypes.take(recursiveIdx + 1).reverse.mkString("'", "', '", "'")
          fail(s"Recursive type(s) detected: $recTypes. Please consider using a custom implicitly accessible codec for " +
            s"this type to control the level of recursion or turn on the '${typeOf[CodecMakerConfig]}.allowRecursiveTypes' " +
            "for the trusted input that will not exceed the thread stack size.")
        }
      }

      sealed trait TypeInfo

      case class JavaEnumValueInfo(value: Tree, name: String)

      case class JavaEnumInfo(valueInfos: List[JavaEnumValueInfo], hasTransformed: Boolean, doEncoding: Boolean) extends TypeInfo {
        val doLinearSearch: Boolean = valueInfos.size <= 8 && valueInfos.foldLeft(0)(_ + _.name.length) <= 64
      }

      // Values that are defined as public non-lazy `val`s of the Scala enumeration object with their `val` names
      case class ScalaEnumInfo(stableValues: List[(Tree, String)]) extends TypeInfo

      case class FieldInfo(symbol: TermSymbol, mappedName: String, tmpName: TermName, getter: MethodSymbol,
                           defaultValue: Option[Tree], resolvedTpe: Type, isTransient: Boolean, isStringified: Boolean)

      case class ClassInfo(tpe: Type, paramLists: List[List[FieldInfo]]) extends TypeInfo {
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
      }

      sealed trait TermNameKey

      case class DecoderMethodKey(tpe: Type, isStringified: Boolean, discriminator: Tree, isOptional: Boolean = false) extends TermNameKey

      case class EncoderMethodKey(tpe: Type, isStringified: Boolean, discriminator: Tree, isOptional: Boolean = false) extends TermNameKey

      case class EqualsMethodKey(tpe: Type) extends TermNameKey

      case class NullValueKey(tpe: Type) extends TermNameKey

      case class ScalaEnumValueKey(tpe: Type) extends TermNameKey

      case class ScalaEnumNameKey(tpe: Type) extends TermNameKey

      case class JavaEnumNameKey(tpe: Type) extends TermNameKey

      case class MathContextValueKey(precision: Int) extends TermNameKey

      val rootTpe = weakTypeOf[A].dealias
      val inferredKeyCodecs = mutable.Map.empty[Type, Tree]
      val inferredValueCodecs = mutable.Map[Type, Tree]((rootTpe, EmptyTree))
      val typeInfos = new mutable.HashMap[Type, TypeInfo]
      val termNames = new mutable.HashMap[TermNameKey, TermName]
      val trees = new mutable.ArrayBuffer[Tree]
      // Indices of unused parameters that are not generated for decoding and encoding methods, so arguments for them are
      // removed from calls of these methods after generation of all trees
      val paramIndices = new mutable.HashMap[TermName, Int] // of `default` and `x` in decoding and encoding methods
      val unusedParamIndices = new mutable.HashMap[TermName, Int]
      var fieldNamesNum = 0

      def findImplicitKeyCodec(tpe: Type): Tree = inferredKeyCodecs.getOrElseUpdate(tpe, {
        c.inferImplicitValue(c.typecheck(tq"com.github.plokhotnyuk.jsoniter_scala.core.JsonKeyCodec[$tpe]", c.TYPEmode).tpe)
      })

      // Implicit codecs of ADT leaf classes cannot write discriminator fields, so they are ignored when derivation of
      // nested classes is turned off
      def findImplicitValueCodec(tpe: Type, isAdtLeaf: Boolean = false): Tree =
        if (isAdtLeaf && !cfg.deriveNestedClasses && cfg.discriminatorFieldName.isDefined) EmptyTree
        else inferredValueCodecs.getOrElseUpdate(tpe, {
          c.inferImplicitValue(c.typecheck(tq"com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[$tpe]", c.TYPEmode).tpe)
        })

      def withMathContextFor(precision: Int): Tree =
        if (precision == java.math.MathContext.DECIMAL128.getPrecision) q"_root_.java.math.MathContext.DECIMAL128"
        else if (precision == java.math.MathContext.DECIMAL64.getPrecision) q"_root_.java.math.MathContext.DECIMAL64"
        else if (precision == java.math.MathContext.DECIMAL32.getPrecision) q"_root_.java.math.MathContext.DECIMAL32"
        else if (precision == java.math.MathContext.UNLIMITED.getPrecision) q"_root_.java.math.MathContext.UNLIMITED"
        else Ident({
          val termNameKey = new MathContextValueKey(precision)
          termNames.getOrElse(termNameKey, {
            val name = TermName(s"mc${termNames.size}")
            termNames.update(termNameKey, name)
            trees += q"private[this] val $name = new _root_.java.math.MathContext($precision, _root_.java.math.RoundingMode.HALF_EVEN)"
            name
          })
        })

      def genDuplicatedKeyError(name: String): Tree = q"in.duplicatedKeyError($name)"

      // Returns a name of the own array of field names for the decoded class. The array is initialized in a separate
      // method to keep the size of the bytecode for codec initialization proportional to the number of classes, not fields
      def withFieldNamesFor(names: List[String]): TermName = {
        val name = TermName(s"ns$fieldNamesNum")
        val initName = TermName(s"nsi$fieldNamesNum")
        fieldNamesNum += 1
        trees += q"private[this] def $initName(): _root_.scala.Array[_root_.java.lang.String] = _root_.scala.Array(..$names)"
        trees += q"private[this] val $name: _root_.scala.Array[_root_.java.lang.String] = $initName()"
        name
      }

      // Uses the local `ns` that is the reference to the array of field names, read from the codec field before parsing
      def genFieldName(offset: Int, i: Tree): Tree =
        if (offset == 0) q"ns($i)"
        else q"ns($i + $offset)"

      def getScalaEnumInfo(tpe: Type): ScalaEnumInfo = typeInfos.getOrElseUpdate(tpe, {
        val e = enumSymbol(tpe)
        val nonStableValues = new mutable.ArrayBuffer[String]
        val stableValues = e.typeSignature.decls.toList.flatMap {
          case t: TermSymbol =>
            if (t.isMethod && t.asMethod.isGetter && t.asMethod.returnType <:< tpe) {
              val reason =
                if (t.isLazy) "lazy"
                else if (!t.isStable) "mutable"
                else if (!t.isPublic) "not public"
                else ""
              if (reason.isEmpty) (q"$e.${t.name}", t.name.decodedName.toString) :: Nil
              else {
                nonStableValues += s"'${t.name.decodedName.toString.trim}' ($reason)"
                Nil
              }
            } else {
              if (!t.isMethod && (t.isVal || t.isVar) && t.getter == NoSymbol && t.typeSignature <:< tpe) {
                nonStableValues += s"'${t.name.decodedName.toString.trim}' (not public)"
              }
              Nil
            }
          case _ => Nil
        }
        if (nonStableValues.nonEmpty) {
          val (parsed, parsing) =
            if (cfg.useScalaEnumValueId) ("parsed", "parsing")
            else ("parsed and serialized", "parsing and serialization")
          warn(s"Values ${nonStableValues.mkString(", ")} of Scala enumeration '${e.fullName}' will be $parsed " +
            s"using a slower lookup. Please consider defining them as public non-lazy 'val's for the fastest $parsing.")
        }
        new ScalaEnumInfo(stableValues)
      }).asInstanceOf[ScalaEnumInfo]

      // Generates writing of a name of the Scala enumeration value (`x`) like for enum ADTs: using `@switch` by indexes
      // of stable values with constant names that are written by `writeConstName`. Indexes of stable values (plus 1, to
      // have `0` for unknown values in case of racy reads of the array) are stored in an array that is indexed by ids
      // of values and initialized lazily once all stable values are initialized.
      // Values that are not stable ones or which actual names are not equal to names of their `val`s are written by
      // `writeName` with their actual names.
      def genWriteScala2EnumerationName(tpe: Type, x: Tree, writeConstName: String => Tree, writeName: Tree => Tree): Tree = {
        val stableValues = getScalaEnumInfo(tpe).stableValues
        val writeActualName = writeName(q"$x.toString")
        if (stableValues.isEmpty) writeActualName
        else {
          val name = {
            val termNameKey = new ScalaEnumNameKey(tpe)
            termNames.getOrElse(termNameKey, {
              val n = termNames.size
              val name = TermName(s"en$n")
              val indexesName = TermName(s"ens$n")
              val indexesInitName = TermName(s"eni$n")
              termNames.update(termNameKey, name)
              trees ++= Seq(
                q"private[this] var $indexesName: _root_.scala.Array[_root_.scala.Int] = null",
                q"""private[this] def $indexesInitName(): _root_.scala.Array[_root_.scala.Int] = {
                      val vs = _root_.scala.Array[_root_.scala.AnyRef](..${stableValues.map(_._1)})
                      val ns = _root_.scala.Array[_root_.java.lang.String](..${stableValues.map(_._2)})
                      var i = 0
                      while (i < vs.length && (vs(i) ne null)) i += 1
                      if (i == vs.length) {
                        var maxId = -1
                        i = 0
                        while (i < vs.length) {
                          val id = vs(i).asInstanceOf[$tpe].id
                          if (id > maxId) maxId = id
                          i += 1
                        }
                        if (maxId > (vs.length << 2) + 64) maxId = -1
                        val is = new _root_.scala.Array[_root_.scala.Int](maxId + 1)
                        i = 0
                        while (i < vs.length) {
                          val v = vs(i)
                          val id = v.asInstanceOf[$tpe].id
                          if (id >= 0 && id <= maxId && v.toString == ns(i)) is(id) = i + 1
                          i += 1
                        }
                        $indexesName = is
                        is
                      } else null
                    }""",
                q"""private[this] def $name(x: $tpe): _root_.scala.Int = {
                      var is = $indexesName
                      if (is eq null) is = $indexesInitName()
                      val i = x.id
                      if ((is ne null) && i >= 0 && i < is.length) is(i)
                      else 0
                    }""")
              name
            })
          }
          val cases = stableValues.map {
            var i = 0
            v =>
              i += 1
              cq"$i => ${writeConstName(v._2)}"
          } :+ cq"_ => $writeActualName"
          q"""($name($x): @_root_.scala.annotation.switch) match {
                case ..$cases
              }"""
        }
      }

      // Generates writing of a name of the Java enum value (`x`) like for enum ADTs: with constant names that are
      // written by `writeConstName`. Small enums are matched by references to values, others are matched using
      // `@switch` by indexes of values. Indexes of values (plus 1, to have `0` for unknown values in case of racy reads
      // of the array) are stored in an array that is indexed by ordinals of values and initialized lazily once all
      // values are initialized.
      // Unknown values are written by `writeName`.
      def genWriteJavaEnumName(tpe: Type, x: Tree, writeConstName: String => Tree, writeName: Tree): Tree = {
        val valueInfos = getJavaEnumInfo(tpe).valueInfos
        if (valueInfos.isEmpty) writeName
        else if (valueInfos.size <= 8) valueInfos.foldRight(writeName) { (v, acc) =>
          q"if ($x eq ${v.value}) ${writeConstName(v.name)} else $acc"
        } else {
          val name = {
            val termNameKey = new JavaEnumNameKey(tpe)
            termNames.getOrElse(termNameKey, {
              val n = termNames.size
              val name = TermName(s"jn$n")
              val indexesName = TermName(s"jns$n")
              val indexesInitName = TermName(s"jni$n")
              termNames.update(termNameKey, name)
              trees ++= Seq(
                q"private[this] var $indexesName: _root_.scala.Array[_root_.scala.Int] = null",
                q"""private[this] def $indexesInitName(): _root_.scala.Array[_root_.scala.Int] = {
                      val vs = _root_.scala.Array[_root_.java.lang.Enum[_]](..${valueInfos.map(_.value)})
                      var i = 0
                      while (i < vs.length && (vs(i) ne null)) i += 1
                      if (i == vs.length) {
                        var maxOrdinal = -1
                        i = 0
                        while (i < vs.length) {
                          val o = vs(i).ordinal
                          if (o > maxOrdinal) maxOrdinal = o
                          i += 1
                        }
                        val is = new _root_.scala.Array[_root_.scala.Int](maxOrdinal + 1)
                        i = 0
                        while (i < vs.length) {
                          is(vs(i).ordinal) = i + 1
                          i += 1
                        }
                        $indexesName = is
                        is
                      } else null
                    }""",
                q"""private[this] def $name(x: $tpe): _root_.scala.Int = {
                      var is = $indexesName
                      if (is eq null) is = $indexesInitName()
                      val i = x.ordinal
                      if ((is ne null) && i < is.length) is(i)
                      else 0
                    }""")
              name
            })
          }
          val cases = valueInfos.map {
            var i = 0
            v =>
              i += 1
              cq"$i => ${writeConstName(v.name)}"
          } :+ cq"_ => $writeName"
          q"""($name($x): @_root_.scala.annotation.switch) match {
                case ..$cases
              }"""
        }
      }

      // Returns a name of the method that looks up a value of the Scala enumeration by id (`(i: Int)`) or by name
      // from the internal char buffer (`(in: JsonReader, l: Int)`) and returns `null` if the value is not found.
      // Values that are defined as public `val`s of the enumeration object (stable values) are matched like enum
      // ADTs: by names using `@switch` by hashes of `val` names for stable values which actual names are checked
      // once to be equal to their `val` names, or by ids using an array that is indexed by ids of stable values.
      // Other values (including ones that are added after the codec creation) are looked up with a slow path and
      // cached in `ConcurrentHashMap`.
      def withScalaEnumLookupFor(tpe: Type): Tree = Ident({
        val termNameKey = new ScalaEnumValueKey(tpe)
        termNames.getOrElse(termNameKey, {
          val n = termNames.size
          val name = TermName(s"el$n")
          val stableName = TermName(s"ev$n")
          val stableInitName = TermName(s"ei$n")
          val cacheName = TermName(s"ec$n")
          val slowName = TermName(s"es$n")
          termNames.update(termNameKey, name)
          val e = enumSymbol(tpe)
          val stableValues = getScalaEnumInfo(tpe).stableValues
          if (cfg.useScalaEnumValueId) {
            trees ++= Seq(
              q"private[this] val $cacheName = new _root_.java.util.concurrent.ConcurrentHashMap[_root_.scala.Int, $tpe]",
              q"""private[this] def $slowName(i: _root_.scala.Int): $tpe = {
                    var x = $cacheName.get(i)
                    if (x eq null) {
                      val it = $e.values.iterator
                      while ((x eq null) && it.hasNext) {
                        val v = it.next()
                        if (v.id == i) x = v.asInstanceOf[$tpe]
                      }
                      if (x ne null) $cacheName.put(i, x)
                    }
                    x
                  }""")
            if (stableValues.isEmpty) trees += q"private[this] def $name(i: _root_.scala.Int): $tpe = $slowName(i)"
            else trees ++= Seq(
              q"@_root_.scala.volatile private[this] var $stableName: _root_.scala.Array[_root_.scala.AnyRef] = null",
              q"""private[this] def $stableInitName(): _root_.scala.Array[_root_.scala.AnyRef] = {
                    val vs = _root_.scala.Array[_root_.scala.AnyRef](..${stableValues.map(_._1)})
                    var i = 0
                    while (i < vs.length && (vs(i) ne null)) i += 1
                    if (i == vs.length) {
                      var maxId = -1
                      i = 0
                      while (i < vs.length) {
                        val id = vs(i).asInstanceOf[$tpe].id
                        if (id > maxId) maxId = id
                        i += 1
                      }
                      if (maxId > (vs.length << 2) + 64) maxId = -1
                      val es = new _root_.scala.Array[_root_.scala.AnyRef](maxId + 1)
                      i = 0
                      while (i < vs.length) {
                        val id = vs(i).asInstanceOf[$tpe].id
                        if (id >= 0 && id <= maxId) es(id) = vs(i)
                        i += 1
                      }
                      $stableName = es
                      es
                    } else null
                  }""",
              q"""private[this] def $name(i: _root_.scala.Int): $tpe = {
                    var vs = $stableName
                    if (vs eq null) vs = $stableInitName()
                    var x: $tpe = null.asInstanceOf[$tpe]
                    if ((vs ne null) && i >= 0 && i < vs.length) x = vs(i).asInstanceOf[$tpe]
                    if (x eq null) x = $slowName(i)
                    x
                  }""")
          } else {
            trees ++= Seq(
              q"""private[this] val $cacheName =
                    new _root_.java.util.concurrent.ConcurrentHashMap[_root_.scala.Int, _root_.scala.Array[_root_.scala.AnyRef]]""",
              q"""private[this] def $slowName(in: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonReader, l: _root_.scala.Int): $tpe = {
                    val h = in.charBufToHashCode(l)
                    var x: $tpe = null.asInstanceOf[$tpe]
                    val b = $cacheName.get(h)
                    if (b ne null) {
                      var j = 0
                      while (j < b.length) {
                        if (in.isCharBufEqualsTo(l, b(j).asInstanceOf[_root_.java.lang.String])) {
                          x = b(j + 1).asInstanceOf[$tpe]
                          j = b.length
                        } else j += 2
                      }
                    }
                    if (x eq null) {
                      val it = $e.values.iterator
                      var s: _root_.java.lang.String = null
                      while ((x eq null) && it.hasNext) {
                        val v = it.next()
                        s = v.toString
                        if (in.isCharBufEqualsTo(l, s)) x = v.asInstanceOf[$tpe]
                      }
                      if (x ne null) {
                        $cacheName.merge(h, _root_.scala.Array[_root_.scala.AnyRef](s, x),
                          new _root_.java.util.function.BiFunction[_root_.scala.Array[_root_.scala.AnyRef], _root_.scala.Array[_root_.scala.AnyRef], _root_.scala.Array[_root_.scala.AnyRef]] {
                            def apply(ob: _root_.scala.Array[_root_.scala.AnyRef], nb: _root_.scala.Array[_root_.scala.AnyRef]): _root_.scala.Array[_root_.scala.AnyRef] = {
                              var j = 0
                              while (j < ob.length && ob(j) != nb(0)) j += 2
                              if (j < ob.length) ob
                              else {
                                val b = _root_.java.util.Arrays.copyOf(ob, ob.length + 2)
                                b(ob.length) = nb(0)
                                b(ob.length + 1) = nb(1)
                                b
                              }
                            }
                          })
                      }
                    }
                    x
                  }""")
            if (stableValues.isEmpty) {
              trees += q"""private[this] def $name(in: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonReader, l: _root_.scala.Int): $tpe =
                             $slowName(in, l)"""
            } else {
              val stableValueInfos = stableValues.zipWithIndex

              def genReadCollisions(vs: collection.Seq[((Tree, String), Int)]): Tree =
                vs.foldRight(q"$slowName(in, l)": Tree) { case (((ref, n), k), acc) =>
                  q"if (in.isCharBufEqualsTo(l, $n) && fs($k)) $ref else $acc"
                }

              val readStable =
                if (stableValues.size <= 8 && stableValues.foldLeft(0)(_ + _._2.length) <= 64) {
                  genReadCollisions(stableValueInfos)
                } else {
                  val hashCode = (v: ((Tree, String), Int)) => JsonReader.toHashCode(v._1._2.toCharArray, v._1._2.length)
                  val cases = groupByOrdered(stableValueInfos)(hashCode).map { case (hash, vs) =>
                    cq"$hash => ${genReadCollisions(vs)}"
                  } :+ cq"_ => $slowName(in, l)"
                  q"""(in.charBufToHashCode(l): @_root_.scala.annotation.switch) match {
                        case ..$cases
                      }"""
                }
              trees ++= Seq(
                q"private[this] var $stableName: _root_.scala.Array[_root_.scala.Boolean] = null",
                q"""private[this] def $stableInitName(): _root_.scala.Array[_root_.scala.Boolean] = {
                      val vs = _root_.scala.Array[_root_.scala.AnyRef](..${stableValues.map(_._1)})
                      val ns = _root_.scala.Array[_root_.java.lang.String](..${stableValues.map(_._2)})
                      var i = 0
                      while (i < vs.length && (vs(i) ne null)) i += 1
                      if (i == vs.length) {
                        val fs = new _root_.scala.Array[_root_.scala.Boolean](vs.length)
                        i = 0
                        while (i < vs.length) {
                          fs(i) = vs(i).toString == ns(i)
                          i += 1
                        }
                        $stableName = fs
                        fs
                      } else null
                    }""",
                q"""private[this] def $name(in: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonReader, l: _root_.scala.Int): $tpe = {
                      var fs = $stableName
                      if (fs eq null) fs = $stableInitName()
                      if (fs eq null) $slowName(in, l)
                      else $readStable
                    }""")
            }
          }
          name
        })
      })


      def getJavaEnumInfo(tpe: Type): JavaEnumInfo = typeInfos.getOrElseUpdate(tpe, {
        val javaEnumValueNameMapper: String => String = n => cfg.javaEnumValueNameMapper.lift(n).getOrElse(n)
        var hasTransformed = false
        var doEncoding = false
        var values = tpe.typeSymbol.asClass.knownDirectSubclasses.toList.map { s: Symbol =>
          val name = s.name.toString
          val transformedName = javaEnumValueNameMapper(name)
          hasTransformed |= name != transformedName
          doEncoding |= isEncodingRequired(transformedName)
          new JavaEnumValueInfo(q"$s", transformedName)
        }
        if (values eq Nil) {
          val comp = companion(tpe)
          values =
            comp.typeSignature.members.sorted.collect { case m: MethodSymbol if m.isGetter && m.returnType.dealias =:= tpe =>
              val name = decodeName(m)
              // Annotations of lazy, inherited from traits, or annotated with `@(named @getter)` values belong to getters
              val transformedName = namedValueOfSymbol(m.accessed, tpe).orElse(namedValueOfSymbol(m, tpe))
                .getOrElse(javaEnumValueNameMapper(name))
              hasTransformed |= name != transformedName
              doEncoding |= isEncodingRequired(transformedName)
              new JavaEnumValueInfo(q"$comp.${TermName(name)}", transformedName)
            }
        }
        val nameCollisions = duplicated(values.map(_.name))
        if (nameCollisions.nonEmpty) {
          val formattedCollisions = nameCollisions.mkString("'", "', '", "'")
          fail(s"Duplicated JSON value(s) defined for '$tpe': $formattedCollisions. Values are derived from value " +
            s"names of the enum that are mapped by the '${typeOf[CodecMakerConfig]}.javaEnumValueNameMapper' function. " +
            s"Result values should be unique per enum class.")
        }
        new JavaEnumInfo(values, hasTransformed, doEncoding)
      }).asInstanceOf[JavaEnumInfo]

      def genReadEnumValue(enumInfo: JavaEnumInfo, unexpectedEnumValueHandler: Tree): Tree = {
        def genReadCollisions(es: collection.Seq[JavaEnumValueInfo]): Tree =
          es.foldRight(unexpectedEnumValueHandler) { (e, acc) =>
            q"if (in.isCharBufEqualsTo(l, ${e.name})) ${e.value} else $acc"
          }

        if (enumInfo.doLinearSearch) genReadCollisions(enumInfo.valueInfos)
        else {
          val hashCode = (e: JavaEnumValueInfo) => JsonReader.toHashCode(e.name.toCharArray, e.name.length)
          val cases = groupByOrdered(enumInfo.valueInfos)(hashCode).map { case (hash, fs) =>
            cq"$hash => ${genReadCollisions(fs)}"
          } :+ cq"_ => $unexpectedEnumValueHandler"
          q"""(in.charBufToHashCode(l): @_root_.scala.annotation.switch) match {
                case ..$cases
              }"""
        }
      }

      def getClassInfo(tpe: Type): ClassInfo = typeInfos.getOrElseUpdate(tpe, {
        case class FieldAnnotations(partiallyMappedName: Option[String], transient: Boolean, stringified: Boolean)

        def hasSupportedAnnotation(m: TermSymbol): Boolean = {
          m.info: Unit // required to enforce the type information completeness and availability of annotations
          m.annotations.exists { a =>
            val tpe = a.tree.tpe
            tpe =:= typeOf[named] || tpe =:= typeOf[transient] || tpe =:= typeOf[stringified] ||
              (cfg.scalaTransientSupport && tpe =:= typeOf[scala.transient])
          }
        }

        def supportedTransientTypeNames: String =
          if (cfg.scalaTransientSupport) s"'${typeOf[transient]}' (or '${typeOf[scala.transient]}')"
          else s"'${typeOf[transient]}'"

        // Looks up the companion only when constructor params have default values
        lazy val module = genModuleRef(tpe, companion(tpe).asModule)
        var getters = Map.empty[String, MethodSymbol]
        var annotations = Map.empty[String, FieldAnnotations]
        tpe.members.foreach {
          case m: MethodSymbol if m.isParamAccessor && m.isGetter => getters = getters.updated(decodeName(m), m)
          case m: TermSymbol if hasSupportedAnnotation(m) =>
            val name = decodeFieldName(m)
            val named = m.annotations.count(_.tree.tpe =:= typeOf[named])
            if (named > 1) fail(s"Duplicated '${typeOf[named]}' defined for '$name' of '$tpe'.")
            val trans = m.annotations.count(a => a.tree.tpe =:= typeOf[transient] ||
              (cfg.scalaTransientSupport && a.tree.tpe =:= typeOf[scala.transient]))
            if (trans > 1) warn(s"Duplicated $supportedTransientTypeNames defined for '$name' of '$tpe'.")
            val strings = m.annotations.count(_.tree.tpe =:= typeOf[stringified])
            if (strings > 1) warn(s"Duplicated '${typeOf[stringified]}' defined for '$name' of '$tpe'.")
            if ((named > 0 || strings > 0) && trans > 0) {
              warn(s"Both $supportedTransientTypeNames and '${typeOf[named]}' or " +
                s"$supportedTransientTypeNames and '${typeOf[stringified]}' defined for '$name' of '$tpe'.")
            }
            val partiallyMappedName = namedValueOpt(m.annotations.find(_.tree.tpe =:= typeOf[named]), tpe)
            annotations = annotations.updated(name, new FieldAnnotations(partiallyMappedName, trans > 0, strings > 0))
          case _ =>
        }
        new ClassInfo(tpe, {
          var i = 0
          val paramLists = tpe.decls.collectFirst {
            case m: MethodSymbol if m.isPrimaryConstructor => m // FIXME: sometimes it cannot be accessed from the place of the `make` call
          }.getOrElse(fail(s"Cannot find a primary constructor for '$tpe'")).paramLists
          paramLists.map(_.map { p =>
            i += 1
            val symbol = p.asTerm
            val name = decodeName(symbol)
            val annotationOption = annotations.get(name)
            val tmpName = TermName(s"_${symbol.name}")
            val resolvedTpe = resolveConcreteType(tpe, symbol.typeSignature.dealias).asSeenFrom(tpe, tpe.typeSymbol).dealias
            val isTransient = annotationOption.exists(_.transient)
            // Default values of transient fields are required to construct instances even when `requireDefaultFields` is on.
            // Value parameters of default methods for non-first parameter lists are applied by `genDefaultValue`
            val defaultValue =
              if ((!cfg.requireDefaultFields || isTransient) && symbol.isParamWithDefault) {
                new Some(q"$module.${TermName("$lessinit$greater$default$" + i)}")
              } else None
            if (isTransient) {
              if (defaultValue eq None) fail(s"Transient field '$name' in class '$tpe' should have default value.")
              new FieldInfo(symbol, name, tmpName, null, defaultValue, resolvedTpe, true, false)
            } else {
              val mappedName = annotationOption.flatMap(_.partiallyMappedName)
                .getOrElse(cfg.fieldNameMapper.lift(name).getOrElse(name))
              val getter = getters.getOrElse(name,
                fail(s"'$name' parameter of '$tpe' should be defined as 'val' or 'var' in the primary constructor."))
              val isStringified = annotationOption.exists(_.stringified)
              new FieldInfo(symbol, mappedName, tmpName, getter, defaultValue, resolvedTpe, false, isStringified)
            }
          })
        })
      }).asInstanceOf[ClassInfo]

      def isValueClass(tpe: Type): Boolean = !isConstType(tpe) && isNonAbstractScalaClass(tpe) &&
        (tpe.typeSymbol.asClass.isDerivedValueClass || cfg.inlineOneValueClasses && !isCollection(tpe) && getClassInfo(tpe).fields.size == 1)

      // Inlined one value classes can have transient fields with default values, so for them the only non-transient
      // field is used to get the value, and transient fields are initialized by default values during construction
      def valueClassValueSymbol(tpe: Type): MethodSymbol =
        if (tpe.typeSymbol.asClass.isDerivedValueClass) tpe.decls.head.asMethod
        else getClassInfo(tpe).fields.head.getter

      def valueClassValueType(tpe: Type): Type =
        if (tpe.typeSymbol.asClass.isDerivedValueClass) resolveConcreteType(tpe, valueClassValueSymbol(tpe).returnType.dealias)
        else getClassInfo(tpe).fields.head.resolvedTpe

      def genNewValueClass(tpe: Type, value: Tree): Tree =
        if (tpe.typeSymbol.asClass.isDerivedValueClass) q"new $tpe($value)"
        else {
          val classInfo = getClassInfo(tpe)
          val paramLists = classInfo.paramLists
          if (paramLists.exists(_.exists(_.isTransient))) {
            val v = TermName(c.freshName("v"))
            val stats = new mutable.ListBuffer[Tree]
            stats += q"val $v = $value"
            val argss = genParamValues(paramLists, tpe, stats, (_, _) => q"$v")
            q"""..$stats
                ${genNew(classInfo, argss)}"""
          } else genNew(classInfo, genParamValues(paramLists, tpe, null, (_, _) => value))
        }

      def genNew(classInfo: ClassInfo, argss: List[List[Tree]]): Tree = q"new ${classInfo.tpe}(...$argss)"

      // Generates values for all params of the primary constructor using provided values for non-transient fields, that
      // can use values of params from preceding parameter lists, and default values for transient fields. If `stats` is
      // not `null` then default values of transient fields are evaluated once in the order of params and stored in local
      // values with fresh names, to pass the same values to the constructor and to default methods of the following
      // parameter lists
      def genParamValues(paramLists: List[List[FieldInfo]], tpe: Type, stats: mutable.ListBuffer[Tree],
                         nonTransientValue: (FieldInfo, List[List[Tree]]) => Tree): List[List[Tree]] = {
        var reversedArgss: List[List[Tree]] = Nil
        paramLists.foreach { params =>
          reversedArgss = params.map { fieldInfo =>
            if (fieldInfo.isTransient) {
              val defaultValue = genDefaultValue(fieldInfo, reversedArgss)
                .getOrElse(fail(s"Transient field '${fieldInfo.symbol.name}' in class '$tpe' should have default value."))
              if (stats eq null) defaultValue
              else {
                val name = TermName(c.freshName("_t"))
                stats += q"val $name: ${fieldInfo.resolvedTpe} = $defaultValue"
                q"$name"
              }
            } else nonTransientValue(fieldInfo, reversedArgss)
          } :: reversedArgss
        }
        reversedArgss.reverse
      }

      // Generates default values for non-transient fields (indexed in the order of fields) using values of params from
      // preceding parameter lists
      def genDefaultValues(paramLists: List[List[FieldInfo]], argss: List[List[Tree]]): mutable.ArrayBuffer[Option[Tree]] = {
        val defaultValues = new mutable.ArrayBuffer[Option[Tree]]
        var reversedPrecedingArgss: List[List[Tree]] = Nil
        var restArgss = argss
        paramLists.foreach { params =>
          params.foreach { fieldInfo =>
            if (!fieldInfo.isTransient) defaultValues += genDefaultValue(fieldInfo, reversedPrecedingArgss)
          }
          reversedPrecedingArgss = restArgss.head :: reversedPrecedingArgss
          restArgss = restArgss.tail
        }
        defaultValues
      }

      // Default methods for params from non-first parameter lists accept values of params from all preceding parameter lists
      def genDefaultValue(fieldInfo: FieldInfo, reversedPrecedingArgss: List[List[Tree]]): Option[Tree] = {
        def genApply(fun: Tree, reversedArgss: List[List[Tree]]): Tree = reversedArgss match {
          case args :: rest => q"${genApply(fun, rest)}(..$args)"
          case _ => fun
        }

        fieldInfo.defaultValue match {
          case Some(dv) => new Some(genApply(dv, reversedPrecedingArgss))
          case _ => None
        }
      }

      // Returns a type of the child class that is accessible from the place of the macro call: `this` references to classes
      // and objects are replaced by the prefix of the parent type if they enclose it, or by paths to these objects otherwise
      def adtChildType(tpe: Type, classSymbol: ClassSymbol): Type = {
        def ownerPath(owner: Symbol): Type =
          if (owner.isModuleClass && !owner.isStatic) singleType(ownerPath(owner.owner), owner.asClass.module)
          else if (owner.isClass) thisType(owner)
          else NoPrefix

        if (classSymbol.isStatic) classSymbol.toType
        else {
          val childTpe = typeRef(ownerPath(classSymbol.owner), classSymbol, classSymbol.toType.typeArgs)
          (tpe.baseType(tpe.typeSymbol).typeConstructor match {
            case TypeRef(pre, tpeSymbol, _) => childTpe.asSeenFrom(pre, tpeSymbol.owner)
            case _ => childTpe
          }) match {
            case resolvedTpe @ TypeRef(_: SingletonType, _, _) => resolvedTpe
            case _ => childTpe // the prefix of the parent type is not a path
          }
        }
      }

      def adtLeafClasses(adtBaseTpe: Type): Seq[Type] = {
        val seen = new mutable.HashSet[Type]
        val subTypes = new mutable.ListBuffer[Type]
        implicit val subTypeOrdering: Ordering[Symbol] = (x: Symbol, y: Symbol) => {
          val xPos  = x.pos
          val yPos  = y.pos
          val xFile = xPos.source.file.absolute
          val yFile = yPos.source.file.absolute
          var diff  = xFile.path.compareTo(yFile.path)
          if (diff == 0) diff = xFile.name.compareTo(yFile.name)
          if (diff == 0) diff = xPos.line.compareTo(yPos.line)
          if (diff == 0) diff = xPos.column.compareTo(yPos.column)
          if (diff == 0) {
            // make sorting stable in case of missing sources for sub-project or *.jar dependencies
            diff = NameTransformer.decode(x.fullName).compareTo(NameTransformer.decode(y.fullName))
          }
          diff
        }

        def collectRecursively(tpe: Type): Unit = {
          val tpeTypeArgs = typeArgs(tpe)
          val tpeClass = tpe.typeSymbol.asClass
          var typeParamsAndArgs = Map.empty[Symbol, Type]
          if (tpeTypeArgs ne Nil) tpeClass.typeParams.zip(tpeTypeArgs).foreach { case (typeParam, typeArg) =>
            typeParamsAndArgs = typeParamsAndArgs.updated(typeParam, typeArg)
          }
          val subClasses = tpeClass.knownDirectSubclasses.toArray
          scala.util.Sorting.stableSort(subClasses)
          subClasses.foreach { s =>
            val classSymbol = s.asClass
            var subTpe = adtChildType(tpe, classSymbol)
            val typeParams = classSymbol.typeParams
            if (typeParams.nonEmpty) {
              val subTpeBaseTypeArgs = typeArgs(subTpe.baseType(tpeClass))
              var subTpeParamsToArgs = Map.empty[Symbol, Type]
              subTpeBaseTypeArgs.zip(tpeTypeArgs).foreach { case (childBaseTypeArg, typeArg) =>
                childBaseTypeArg match {
                  case TypeRef(_, typeParam, Nil) => subTpeParamsToArgs = subTpeParamsToArgs.updated(typeParam, typeArg)
                  case _ =>
                }
              }
              subTpe = appliedType(subTpe.typeConstructor, typeParams.map { typeParam =>
                subTpeParamsToArgs.getOrElse(typeParam, typeParamsAndArgs.getOrElse(typeParam, fail {
                  s"Cannot resolve generic type(s) for '$subTpe'. Please provide a custom implicitly accessible codec for it."
                }))
              })
            }
            if (isSealedClass(subTpe)) collectRecursively(subTpe)
            else if (isValueClass(subTpe)) {
              fail("'AnyVal' and one value classes with 'CodecMakerConfig.withInlineOneValueClasses(true)' are not " +
                s"supported as leaf classes for ADT with base '$adtBaseTpe'.")
            } else if (isNonAbstractScalaClass(subTpe)) {
              if (seen.add(subTpe)) subTypes += subTpe
            } else fail((if (s.isAbstract) {
              "Only sealed intermediate traits or abstract classes are supported."
            } else {
              "Only concrete (no free type parameters) Scala classes & objects are supported for ADT leaf classes."
            }) + s" Please consider using of them for ADT with base '$adtBaseTpe' or provide a custom implicitly accessible codec for the ADT base.")
          }
          if (isNonAbstractScalaClass(tpe)) {
            if (seen.add(tpe)) subTypes += tpe
          }
        }

        collectRecursively(adtBaseTpe)
        if (subTypes.isEmpty) fail(s"Cannot find leaf classes for ADT base '$adtBaseTpe'. " +
          "Please add them or provide a custom implicitly accessible codec for the ADT base.")
        subTypes.toList
      }

      def genIsExpectedKey(name: String): Tree =
        if (isEncodingRequired(name)) q"in.isCharBufEqualsTo(in.readKeyAsCharBuf(), $name)"
        else { // Fast path: match non-escaped bytes of the key without parsing it to the char buffer
          q"""{
                val l = in.readKeyAsCharBufOrNonEscapedAsciiMatch($name)
                l < 0 || in.isCharBufEqualsTo(l, $name)
              }"""
        }

      def genReadKey(types: List[Type]): Tree = {
        val tpe = types.head
        val implKeyCodec = findImplicitKeyCodec(tpe)
        if (implKeyCodec.nonEmpty) q"$implKeyCodec.decodeKey(in)"
        else if (tpe =:= typeOf[String]) q"in.readKeyAsString()"
        else if (tpe =:= definitions.BooleanTpe || tpe =:= typeOf[java.lang.Boolean]) q"in.readKeyAsBoolean()"
        else if (tpe =:= definitions.ByteTpe || tpe =:= typeOf[java.lang.Byte]) q"in.readKeyAsByte()"
        else if (tpe =:= definitions.CharTpe || tpe =:= typeOf[java.lang.Character]) q"in.readKeyAsChar()"
        else if (tpe =:= definitions.ShortTpe || tpe =:= typeOf[java.lang.Short]) q"in.readKeyAsShort()"
        else if (tpe =:= definitions.IntTpe || tpe =:= typeOf[java.lang.Integer]) q"in.readKeyAsInt()"
        else if (tpe =:= definitions.LongTpe || tpe =:= typeOf[java.lang.Long]) q"in.readKeyAsLong()"
        else if (tpe =:= definitions.FloatTpe || tpe =:= typeOf[java.lang.Float]) q"in.readKeyAsFloat()"
        else if (tpe =:= definitions.DoubleTpe || tpe =:= typeOf[java.lang.Double]) q"in.readKeyAsDouble()"
        else if (tpe =:= typeOf[BigInt]) q"in.readKeyAsBigInt(${cfg.bigIntDigitsLimit})"
        else if (tpe =:= typeOf[BigDecimal]) {
          val mc = withMathContextFor(cfg.bigDecimalPrecision)
          q"in.readKeyAsBigDecimal($mc, ${cfg.bigDecimalScaleLimit}, ${cfg.bigDecimalDigitsLimit})"
        } else if (tpe =:= typeOf[java.util.UUID]) q"in.readKeyAsUUID()"
        else if (tpe =:= typeOf[Duration]) q"in.readKeyAsDuration()"
        else if (tpe =:= typeOf[Instant]) q"in.readKeyAsInstant()"
        else if (tpe =:= typeOf[LocalDate]) q"in.readKeyAsLocalDate()"
        else if (tpe =:= typeOf[LocalDateTime]) q"in.readKeyAsLocalDateTime()"
        else if (tpe =:= typeOf[LocalTime]) q"in.readKeyAsLocalTime()"
        else if (tpe =:= typeOf[MonthDay]) q"in.readKeyAsMonthDay()"
        else if (tpe =:= typeOf[OffsetDateTime]) q"in.readKeyAsOffsetDateTime()"
        else if (tpe =:= typeOf[OffsetTime]) q"in.readKeyAsOffsetTime()"
        else if (tpe =:= typeOf[Period]) q"in.readKeyAsPeriod()"
        else if (tpe =:= typeOf[Year]) q"in.readKeyAsYear()"
        else if (tpe =:= typeOf[YearMonth]) q"in.readKeyAsYearMonth()"
        else if (tpe =:= typeOf[ZonedDateTime]) q"in.readKeyAsZonedDateTime()"
        else if (tpe =:= typeOf[ZoneId]) q"in.readKeyAsZoneId()"
        else if (tpe =:= typeOf[ZoneOffset]) q"in.readKeyAsZoneOffset()"
        else if ({
          checkRecursionInTypes(types)
          isValueClass(tpe) && checkNestedKeyDerivation(tpe)
        }) genNewValueClass(tpe, genReadKey(valueClassValueType(tpe) :: types))
        else if (tpe <:< typeOf[Enumeration#Value] && checkNestedKeyDerivation(tpe)) {
          val el = withScalaEnumLookupFor(tpe)
          if (cfg.useScalaEnumValueId) {
            q"""val i = in.readKeyAsInt()
                val x = $el(i)
                if (x eq null) in.enumValueError(i.toString)
                x"""
          } else {
            q"""val l = in.readKeyAsCharBuf()
                val x = $el(in, l)
                if (x eq null) in.enumValueError(l)
                x"""
          }
        } else if (isJavaEnum(tpe) && checkNestedKeyDerivation(tpe)) {
          q"""val l = in.readKeyAsCharBuf()
              ${genReadEnumValue(getJavaEnumInfo(tpe), q"in.enumValueError(l)")}"""
        } else if (isConstType(tpe)) {
          tpe match {
            case ConstantType(Constant(v: String)) =>
              q"""if (!${genIsExpectedKey(v)}) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Boolean)) =>
              q"""if (in.readKeyAsBoolean() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Byte)) =>
              q"""if (in.readKeyAsByte() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Char)) =>
              q"""if (in.readKeyAsChar() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Short)) =>
              q"""if (in.readKeyAsShort() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Int)) =>
              q"""if (in.readKeyAsInt() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Long)) =>
              q"""if (in.readKeyAsLong() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Float)) =>
              q"""if (in.readKeyAsFloat() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case ConstantType(Constant(v: Double)) =>
              q"""if (in.readKeyAsDouble() != $v) in.decodeError(${"expected key: \"" + v + '"'}); $v"""
            case _ => cannotFindKeyCodecError(tpe)
          }
        } else cannotFindKeyCodecError(tpe)
      }

      def genReadNullOrTokenError(t: Tree): Tree =
        if (cfg.allowNullForCollections) q"in.readNullOrTokenError(default, $t)"
        else q"in.readNullOrTokenError(null, $t)"

      def genReadArray(newBuilder: Tree, readVal: Tree, result: Tree = q"x"): Tree =
        q"""if (in.isNextToken('[')) {
              if (in.isNextToken(']')) default
              else {
                in.rollbackToken()
                ..$newBuilder
                while ({
                  ..$readVal
                  in.isNextToken(',')
                }) ()
                if (in.isCurrentToken(']')) $result
                else in.arrayEndOrCommaError()
              }
            } else ${genReadNullOrTokenError(q"'['")}"""

      def genReadSet(newBuilder: Tree, readVal: Tree, result: Tree = q"x"): Tree =
        if (cfg.setMaxInsertNumber == Int.MaxValue) genReadArray(newBuilder, readVal, result)
        else {
          q"""if (in.isNextToken('[')) {
                if (in.isNextToken(']')) default
                else {
                  in.rollbackToken()
                  ..$newBuilder
                  var i = 0
                  while ({
                    ..$readVal
                    i += 1
                    if (i > ${cfg.setMaxInsertNumber}) in.decodeError("too many set inserts")
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken(']')) $result
                  else in.arrayEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'['")}"""
        }

      def genReadMap(newBuilder: Tree, readKV: Tree, result: Tree = q"x"): Tree =
        if (cfg.mapMaxInsertNumber == Int.MaxValue) {
          q"""if (in.isNextToken('{')) {
                if (in.isNextToken('}')) default
                else {
                  in.rollbackToken()
                  ..$newBuilder
                  while ({
                    ..$readKV
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken('}')) $result
                  else in.objectEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'{'")}"""
        } else {
          q"""if (in.isNextToken('{')) {
                if (in.isNextToken('}')) default
                else {
                  in.rollbackToken()
                  ..$newBuilder
                  var i = 0
                  while ({
                    ..$readKV
                    i += 1
                    if (i > ${cfg.mapMaxInsertNumber}) in.decodeError("too many map inserts")
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken('}')) $result
                  else in.objectEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'{'")}"""
        }

      def genReadMapAsArray(newBuilder: Tree, readKV: Tree, result: Tree = q"x"): Tree =
        if (cfg.mapMaxInsertNumber == Int.MaxValue) {
          q"""if (in.isNextToken('[')) {
                if (in.isNextToken(']')) default
                else {
                  in.rollbackToken()
                  ..$newBuilder
                  while ({
                    if (in.isNextToken('[')) {
                      ..$readKV
                      if (!in.isNextToken(']')) in.arrayEndError()
                    } else in.decodeError("expected '['")
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken(']')) $result
                  else in.arrayEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'['")}"""
        } else {
          q"""if (in.isNextToken('[')) {
                if (in.isNextToken(']')) default
                else {
                  in.rollbackToken()
                  ..$newBuilder
                  var i = 0
                  while ({
                    if (in.isNextToken('[')) {
                      ..$readKV
                      i += 1
                      if (i > ${cfg.mapMaxInsertNumber}) in.decodeError("too many map inserts")
                      if (!in.isNextToken(']')) in.arrayEndError()
                    } else in.decodeError("expected '['")
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken(']')) $result
                  else in.arrayEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'['")}"""
        }

      def genReadIntMap(tpe1: Type, empty: Tree, readKey: Tree, readVal: Tree): Tree = {
        val checkInsertNumber =
          if (cfg.mapMaxInsertNumber == Int.MaxValue) q"()"
          else q"""if (n > ${cfg.mapMaxInsertNumber}) in.decodeError("too many map inserts")"""
        val storeEntry =
          q"""val i = n - 16
              if (i < 0) x = x.updated(k, v)
              else {
                if (i == 0) {
                  ks = new _root_.scala.Array[Long](16)
                  vs = new _root_.scala.Array[AnyRef](16)
                } else if (i == ks.length) {
                  ks = _root_.java.util.Arrays.copyOf(ks, i << 1)
                  vs = _root_.java.util.Arrays.copyOf(vs, i << 1)
                }
                ks(i) = (k ^ 0x80000000).toLong << 32 | i
                vs(i) = v.asInstanceOf[AnyRef]
              }
              n += 1
              $checkInsertNumber"""
        // Builds an int map from keys and values in one pass without path copying of `updated` calls: each key is
        // stored in the high 32 bits of `ks` with the sign bit flipped (to get the unsigned order of `IntMap` for sorted
        // long values) and with an index of the value in `vs` stored in the low 32 bits (to keep the last value for
        // duplicated keys)
        val result =
          q"""if (n <= 16) x
              else {
                def build(ks: _root_.scala.Array[Long], vs: _root_.scala.Array[AnyRef], from: Int,
                          to: Int): _root_.scala.collection.immutable.IntMap[AnyRef] = {
                  val k1 = (ks(from) >> 32).toInt
                  val kv2 = ks(to - 1)
                  val d = k1 ^ (kv2 >> 32).toInt
                  if (d == 0) _root_.scala.collection.immutable.IntMap.singleton(k1 ^ 0x80000000, vs(kv2.toInt))
                  else {
                    val m = _root_.java.lang.Integer.highestOneBit(d)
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

                val l = n - 16
                var i = 1
                while (i < l && ks(i - 1) < ks(i)) i += 1
                if (i != l) _root_.java.util.Arrays.sort(ks, 0, l)
                x ++ build(ks, vs, 0, l).asInstanceOf[_root_.scala.collection.immutable.IntMap[$tpe1]]
              }"""
        if (cfg.mapAsArray) {
          q"""if (in.isNextToken('[')) {
                if (in.isNextToken(']')) default
                else {
                  in.rollbackToken()
                  var x = $empty
                  var ks: _root_.scala.Array[Long] = null
                  var vs: _root_.scala.Array[AnyRef] = null
                  var n = 0
                  while ({
                    if (in.isNextToken('[')) {
                      val k = $readKey
                      val v = { if (in.isNextToken(',')) $readVal else in.commaError() }
                      ..$storeEntry
                      if (!in.isNextToken(']')) in.arrayEndError()
                    } else in.decodeError("expected '['")
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken(']')) $result
                  else in.arrayEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'['")}"""
        } else {
          q"""if (in.isNextToken('{')) {
                if (in.isNextToken('}')) default
                else {
                  in.rollbackToken()
                  var x = $empty
                  var ks: _root_.scala.Array[Long] = null
                  var vs: _root_.scala.Array[AnyRef] = null
                  var n = 0
                  while ({
                    val k = $readKey
                    val v = $readVal
                    ..$storeEntry
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken('}')) $result
                  else in.objectEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'{'")}"""
        }
      }

      def genReadLongMap(tpe1: Type, empty: Tree, readKey: Tree, readVal: Tree): Tree = {
        val checkInsertNumber =
          if (cfg.mapMaxInsertNumber == Int.MaxValue) q"()"
          else q"""if (n > ${cfg.mapMaxInsertNumber}) in.decodeError("too many map inserts")"""
        val storeEntry =
          q"""val i = n - 16
              if (i < 0) x = x.updated(k, v)
              else {
                if (i == 0) {
                  ks = new _root_.scala.Array[Long](16)
                  vs = new _root_.scala.Array[AnyRef](16)
                } else if (i == ks.length) {
                  ks = _root_.java.util.Arrays.copyOf(ks, i << 1)
                  vs = _root_.java.util.Arrays.copyOf(vs, i << 1)
                }
                ks(i) = k
                vs(i) = v.asInstanceOf[AnyRef]
              }
              n += 1
              $checkInsertNumber"""
        // Builds a long map from keys and values in one pass without path copying of `updated` calls: keys are sorted
        // in the unsigned order of `LongMap` together with values using a stable sort (to keep the last value for
        // duplicated keys)
        val result =
          q"""if (n <= 16) x
              else {
                def sort(ks: _root_.scala.Array[_root_.scala.Long], vs: _root_.scala.Array[_root_.scala.AnyRef],
                         n: _root_.scala.Int): _root_.scala.Unit =
                  if (n < 64) { // stable insertion sort
                    var i = 1
                    while (i < n) {
                      val k = ks(i)
                      val v = vs(i)
                      var j = i - 1
                      while (j >= 0 && ks(j) + _root_.scala.Long.MinValue > k + _root_.scala.Long.MinValue) {
                        ks(j + 1) = ks(j)
                        vs(j + 1) = vs(j)
                        j -= 1
                      }
                      ks(j + 1) = k
                      vs(j + 1) = v
                      i += 1
                    }
                  } else { // stable LSD radix sort with skipping of passes for bytes that are the same for all keys
                    var ks1 = ks
                    var vs1 = vs
                    var ks2 = new _root_.scala.Array[Long](n)
                    var vs2 = new _root_.scala.Array[AnyRef](n)
                    val cs = new _root_.scala.Array[Int](256)
                    var s = 0
                    while (s < 64) {
                      _root_.java.util.Arrays.fill(cs, 0)
                      var i = 0
                      while (i < n) {
                        val b = (ks1(i) >>> s).toInt & 0xFF
                        cs(b) += 1
                        i += 1
                      }
                      if (cs((ks1(0) >>> s).toInt & 0xFF) != n) {
                        var sum = 0
                        var b = 0
                        while (b < 256) {
                          val c = cs(b)
                          cs(b) = sum
                          sum += c
                          b += 1
                        }
                        i = 0
                        while (i < n) {
                          val k = ks1(i)
                          val b = (k >>> s).toInt & 0xFF
                          val j = cs(b)
                          ks2(j) = k
                          vs2(j) = vs1(i)
                          cs(b) = j + 1
                          i += 1
                        }
                        val tks = ks1
                        ks1 = ks2
                        ks2 = tks
                        val tvs = vs1
                        vs1 = vs2
                        vs2 = tvs
                      }
                      s += 8
                    }
                    if (ks1 ne ks) {
                      _root_.java.lang.System.arraycopy(ks1, 0, ks, 0, n)
                      _root_.java.lang.System.arraycopy(vs1, 0, vs, 0, n)
                    }
                  }

                def build(ks: _root_.scala.Array[Long], vs: _root_.scala.Array[AnyRef], from: Int,
                          to: Int): _root_.scala.collection.immutable.LongMap[AnyRef] = {
                  val k1 = ks(from)
                  val d = k1 ^ ks(to - 1)
                  if (d == 0) _root_.scala.collection.immutable.LongMap.singleton(k1, vs(to - 1))
                  else {
                    val m = _root_.java.lang.Long.highestOneBit(d)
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

                val l = n - 16
                var i = 1
                while (i < l && ks(i - 1) + _root_.scala.Long.MinValue < ks(i) + _root_.scala.Long.MinValue) i += 1
                if (i != l) sort(ks, vs, l)
                x ++ build(ks, vs, 0, l).asInstanceOf[_root_.scala.collection.immutable.LongMap[$tpe1]]
              }"""
        if (cfg.mapAsArray) {
          q"""if (in.isNextToken('[')) {
                if (in.isNextToken(']')) default
                else {
                  in.rollbackToken()
                  var x = $empty
                  var ks: _root_.scala.Array[Long] = null
                  var vs: _root_.scala.Array[AnyRef] = null
                  var n = 0
                  while ({
                    if (in.isNextToken('[')) {
                      val k = $readKey
                      val v = { if (in.isNextToken(',')) $readVal else in.commaError() }
                      ..$storeEntry
                      if (!in.isNextToken(']')) in.arrayEndError()
                    } else in.decodeError("expected '['")
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken(']')) $result
                  else in.arrayEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'['")}"""
        } else {
          q"""if (in.isNextToken('{')) {
                if (in.isNextToken('}')) default
                else {
                  in.rollbackToken()
                  var x = $empty
                  var ks: _root_.scala.Array[Long] = null
                  var vs: _root_.scala.Array[AnyRef] = null
                  var n = 0
                  while ({
                    val k = $readKey
                    val v = $readVal
                    ..$storeEntry
                    in.isNextToken(',')
                  }) ()
                  if (in.isCurrentToken('}')) $result
                  else in.objectEndOrCommaError()
                }
              } else ${genReadNullOrTokenError(q"'{'")}"""
        }
      }

      @tailrec
      def genWriteKey(x: Tree, types: List[Type]): Tree = {
        val tpe = types.head
        val implKeyCodec = findImplicitKeyCodec(tpe)
        if (implKeyCodec.nonEmpty) q"$implKeyCodec.encodeKey($x, out)"
        else if (tpe =:= typeOf[String] || tpe =:= definitions.BooleanTpe || tpe =:= typeOf[java.lang.Boolean] ||
          tpe =:= definitions.ByteTpe || tpe =:= typeOf[java.lang.Byte] || tpe =:= definitions.CharTpe ||
          tpe =:= typeOf[java.lang.Character] || tpe =:= definitions.ShortTpe || tpe =:= typeOf[java.lang.Short] ||
          tpe =:= definitions.IntTpe || tpe =:= typeOf[java.lang.Integer] || tpe =:= definitions.LongTpe ||
          tpe =:= typeOf[java.lang.Long] || tpe =:= definitions.FloatTpe || tpe =:= typeOf[java.lang.Float] ||
          tpe =:= definitions.DoubleTpe || tpe =:= typeOf[java.lang.Double] || tpe =:= typeOf[BigInt] ||
          tpe =:= typeOf[BigDecimal] || tpe =:= typeOf[java.util.UUID] || tpe =:= typeOf[Duration] ||
          tpe =:= typeOf[Instant] || tpe =:= typeOf[LocalDate] || tpe =:= typeOf[LocalDateTime] ||
          tpe =:= typeOf[LocalTime] || tpe =:= typeOf[MonthDay] || tpe =:= typeOf[OffsetDateTime] ||
          tpe =:= typeOf[OffsetTime] || tpe =:= typeOf[Period] || tpe =:= typeOf[Year] || tpe =:= typeOf[YearMonth] ||
          tpe =:= typeOf[ZonedDateTime] || tpe =:= typeOf[ZoneId] || tpe =:= typeOf[ZoneOffset]) q"out.writeKey($x)"
        else if ({
          checkRecursionInTypes(types)
          isValueClass(tpe) && checkNestedKeyDerivation(tpe)
        }) genWriteKey(q"$x.${valueClassValueSymbol(tpe)}", valueClassValueType(tpe) :: types)
        else if (tpe <:< typeOf[Enumeration#Value] && checkNestedKeyDerivation(tpe)) {
          if (cfg.useScalaEnumValueId) q"out.writeKey($x.id)"
          else genWriteScala2EnumerationName(tpe, x, genWriteConstantKey(_), s => q"out.writeKey($s)")
        } else if (isJavaEnum(tpe) && checkNestedKeyDerivation(tpe)) {
          val enumInfo = getJavaEnumInfo(tpe)
          genWriteJavaEnumName(tpe, x, genWriteConstantKey(_), {
            if (enumInfo.hasTransformed) q"""out.encodeError("illegal enum value: " + $x)"""
            else if (enumInfo.doEncoding) q"out.writeKey($x.name)"
            else q"out.writeNonEscapedAsciiKey($x.name)"
          })
        } else if (isConstType(tpe)) {
          tpe match {
            case ConstantType(Constant(s: String)) => genWriteConstantKey(s)
            case ConstantType(Constant(_: Boolean)) | ConstantType(Constant(_: Byte)) | ConstantType(Constant(_: Char)) |
              ConstantType(Constant(_: Short)) | ConstantType(Constant(_: Int)) | ConstantType(Constant(_: Long)) |
              ConstantType(Constant(_: Float)) | ConstantType(Constant(_: Double)) => q"out.writeKey($x)"
            case _ => cannotFindKeyCodecError(tpe)
          }
        } else cannotFindKeyCodecError(tpe)
      }

      def genWriteConstantKey(name: String): Tree =
        if (isEncodingRequired(name)) q"out.writeKey($name)"
        else q"out.writeNonEscapedAsciiKey($name)"

      def genWriteConstantVal(value: String): Tree =
        if (isEncodingRequired(value)) q"out.writeVal($value)"
        else q"out.writeNonEscapedAsciiVal($value)"

      def genWriteArray(x: Tree, writeVal: Tree): Tree =
        q"""out.writeArrayStart()
            $x.foreach { x =>
              ..$writeVal
            }
            out.writeArrayEnd()"""

      def genWriteArray2(x: Tree, writeVal: Tree): Tree =
        q"""out.writeArrayStart()
            while ($x.hasNext) {
              val v = $x.next()
              ..$writeVal
            }
            out.writeArrayEnd()"""

      def genWriteMap(x: Tree, writeKey: Tree, writeVal: Tree): Tree =
        q"""out.writeObjectStart()
            $x.foreach { kv =>
              ..$writeKey
              ..$writeVal
            }
            out.writeObjectEnd()"""

      def genWriteMapAsArray(x: Tree, writeKey: Tree, writeVal: Tree): Tree =
        q"""out.writeArrayStart()
            $x.foreach { kv =>
              out.writeArrayStart()
              ..$writeKey
              ..$writeVal
              out.writeArrayEnd()
            }
            out.writeArrayEnd()"""

      def genWriteMapScala213(x: Tree, writeKey: Tree, writeVal: Tree): Tree =
        q"""out.writeObjectStart()
            $x.foreachEntry { (k, v) =>
              ..$writeKey
              ..$writeVal
            }
            out.writeObjectEnd()"""

      def genWriteMapAsArrayScala213(x: Tree, writeKey: Tree, writeVal: Tree): Tree =
        q"""out.writeArrayStart()
            $x.foreachEntry { (k, v) =>
              out.writeArrayStart()
              ..$writeKey
              ..$writeVal
              out.writeArrayEnd()
            }
            out.writeArrayEnd()"""

      def cannotFindKeyCodecError(tpe: Type): Nothing =
        fail(s"No implicit '${typeOf[JsonKeyCodec[?]]}' defined for '$tpe'.")

      // Returns `true` if a key codec for the type can be derived, otherwise fails
      def checkNestedKeyDerivation(tpe: Type): Boolean = cfg.deriveNestedClasses ||
        fail(s"No implicit '${typeOf[JsonKeyCodec[?]]}' defined for '$tpe'. Please provide an implicitly accessible " +
          s"codec for it or turn on the '${typeOf[CodecMakerConfig]}.deriveNestedClasses' option.")

      def cannotFindValueCodecError(tpe: Type): Nothing =
        fail(if (tpe.typeSymbol.isAbstract && !tpe.typeSymbol.isFinal) {
          "Only sealed traits or abstract classes are supported as an ADT base. " +
            s"Please consider sealing the '$tpe' or provide a custom implicitly accessible codec for it."
        } else s"No implicit '${typeOf[JsonValueCodec[?]]}' defined for '$tpe'.")

      // Returns `true` if a codec for the class can be derived: for the root type, recursive references to it, options,
      // and leaf classes of derived ADTs, or when `deriveNestedClasses` is turned on, otherwise fails
      def checkNestedClassDerivation(types: List[Type], isAdtLeaf: Boolean): Boolean =
        cfg.deriveNestedClasses || isAdtLeaf || {
          val tpe = types.head
          tpe =:= types.last || tpe <:< typeOf[Option[?]]
        } || fail(s"No implicit '${typeOf[JsonValueCodec[?]]}' defined for '${types.head}'. Please provide an " +
          s"implicitly accessible codec for it or turn on the '${typeOf[CodecMakerConfig]}.deriveNestedClasses' option.")

      def namedValueOpt(namedOpt: Option[Annotation], tpe: Type): Option[String] = namedOpt.map { a =>
        a.tree.children.tail.collectFirst { case Literal(Constant(s: String)) => s }.getOrElse {
          try c.eval(c.Expr[named](c.untypecheck(a.tree.duplicate))).name catch {
            case ex: Throwable =>
              fail(s"Cannot evaluate a parameter of the '@named' annotation in type '$tpe'. " +
                "It should not depend on code from the same compilation module where the 'make' macro is called. " +
                "Use a separated submodule of the project to compile all such dependencies before their usage " +
                s"for generation of codecs. Cause:\n$ex")
          }
        }
      }

      def namedValueOfSymbol(symbol: Symbol, tpe: Type): Option[String] = {
        val named = symbol.annotations.filter(_.tree.tpe =:= typeOf[named])
        if (named.size > 1) fail(s"Duplicated '${typeOf[named]}' defined for '$tpe'.")
        namedValueOpt(named.headOption, tpe)
      }

      val unexpectedFieldHandler =
        if (cfg.skipUnexpectedFields) q"in.skip()"
        else q"in.unexpectedKeyError(l)"
      val skipDiscriminatorField =
        if (cfg.checkFieldDuplication) {
          q"""if (pd) {
                pd = false
                in.skip()
              } else ${genDuplicatedKeyError(cfg.discriminatorFieldName.getOrElse(""))}"""
        } else q"in.skip()"

      def discriminatorValue(tpe: Type): String =
        namedValueOfSymbol(tpe.typeSymbol, tpe).getOrElse(cfg.adtLeafClassNameMapper(fullClassName(tpe.typeSymbol)))

      // Full names of classes and objects that are passed to `adtLeafClassNameMapper`, e.g. `pkg.Outer.Inner`
      def fullClassName(symbol: Symbol): String = NameTransformer.decode(symbol.fullName)

      def checkFieldNameCollisions(tpe: Type, names: Seq[String]): Unit = {
        val collisions = duplicated(names)
        if (collisions.nonEmpty) {
          val formattedCollisions = collisions.mkString("'", "', '", "'")
          fail(s"Duplicated JSON key(s) defined for '$tpe': $formattedCollisions. Keys are derived from field names of " +
            s"the class that are mapped by the '${typeOf[CodecMakerConfig]}.fieldNameMapper' function or can be overridden " +
            s"by '${typeOf[named]}' annotation(s). Result keys should be unique and should not match with a key for the " +
            s"discriminator field that is specified by the '${typeOf[CodecMakerConfig]}.discriminatorFieldName' option.")
        }
      }

      def checkDiscriminatorValueCollisions(tpe: Type, names: Seq[String]): Unit = {
        val collisions = duplicated(names)
        if (collisions.nonEmpty) {
          val formattedCollisions = collisions.mkString("'", "', '", "'")
          fail(s"Duplicated discriminator defined for ADT base '$tpe': $formattedCollisions. Values for leaf classes of ADT " +
            s"that are returned by the '${typeOf[CodecMakerConfig]}.adtLeafClassNameMapper' function should be unique.")
        }
      }

      def withNullValueFor(tpe: Type)(f: => Tree): Tree = Ident({
        val termNameKey = new NullValueKey(tpe)
        termNames.getOrElse(termNameKey, {
          val name = TermName(s"c${termNames.size}")
          termNames.update(termNameKey, name)
          trees += q"private[this] val $name: $tpe = $f"
          name
        })
      })

      def withEqualsFor(termNameKey: EqualsMethodKey, arg1: Tree, arg2: Tree)(f: => Tree): Tree = {
        val equalsMethodName = termNames.getOrElse(termNameKey, {
          val name = TermName(s"q${termNames.size}")
          termNames.update(termNameKey, name)
          val mTpe = termNameKey.tpe
          trees += q"private[this] def $name(x1: $mTpe, x2: $mTpe): _root_.scala.Boolean = $f"
          name
        })
        q"$equalsMethodName($arg1, $arg2)"
      }

      def genArrayEquals(tpe: Type): Tree = {
        val tpe1 = typeArg1(tpe)
        if (tpe1 <:< typeOf[Array[?]]) {
          val equals = withEqualsFor(new EqualsMethodKey(tpe1), q"x1(i)", q"x2(i)")(genArrayEquals(tpe1))
          q"""(x1 eq x2) || ((x1 ne null) && (x2 ne null) && {
                val l = x1.length
                (x2.length == l) && {
                  var i = 0
                  while (i < l && $equals) i += 1
                  i == l
                }
              })"""
        } else if (tpe1 <:< typeOf[AnyRef] || isValueClass(tpe1)) { // arrays store value classes as objects
          q"""_root_.java.util.Arrays.equals(x1.asInstanceOf[_root_.scala.Array[_root_.scala.AnyRef]],
                x2.asInstanceOf[_root_.scala.Array[_root_.scala.AnyRef]])"""
        } else if (isConstType(tpe1)) {
          val arrayTpe = tq"_root_.scala.Array[${tpe1.widen}]"
          q"_root_.java.util.Arrays.equals(x1.asInstanceOf[$arrayTpe], x2.asInstanceOf[$arrayTpe])"
        } else q"_root_.java.util.Arrays.equals(x1, x2)"
      }

      def withDecoderFor(termNameKey: DecoderMethodKey, arg: Tree)(f: => Tree): Tree = {
        val decodeMethodName = termNames.getOrElse(termNameKey, {
          val name = TermName(s"d${termNames.size}")
          termNames.update(termNameKey, name)
          paramIndices.update(name, 1)
          val mTpe = termNameKey.tpe
          trees += q"private[this] def $name(in: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonReader, default: $mTpe): $mTpe = $f"
          name
        })
        q"$decodeMethodName(in, $arg)"
      }

      def withEncoderFor(termNameKey: EncoderMethodKey, arg: Tree)(f: => Tree): Tree = {
        val encodeMethodName = termNames.getOrElse(termNameKey, {
          val name = TermName(s"e${termNames.size}")
          termNames.update(termNameKey, name)
          paramIndices.update(name, 0)
          val mTpe = termNameKey.tpe
          trees += q"private[this] def $name(x: $mTpe, out: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonWriter): _root_.scala.Unit = $f"
          name
        })
        q"$encodeMethodName($arg, out)"
      }

      // Returns `true` for types of fields of classes with more than 64 fields
      def isFieldOfWideType(types: List[Type]): Boolean =
        types.tail.headOption.exists(typeInfos.get(_).exists {
          case classInfo: ClassInfo => classInfo.fields.size > 64
          case _ => false
        })

      // Code for options is inlined, except for fields of wide types, where own methods keep decoding and encoding of all
      // fields small. Keys differ from ones for nested options that are parsed and serialized as ADTs
      def withOptionalDecoderFor(types: List[Type], isStringified: Boolean, default: Tree)(f: Tree => Tree): Tree =
        if (isFieldOfWideType(types)) {
          withDecoderFor(new DecoderMethodKey(types.head, isStringified, EmptyTree, true), default)(f(q"default"))
        } else f(default)

      def withOptionalEncoderFor(types: List[Type], isStringified: Boolean, m: Tree)(f: Tree => Tree): Tree =
        if (isFieldOfWideType(types)) {
          withEncoderFor(new EncoderMethodKey(types.head, isStringified, EmptyTree, true), m)(f(q"x"))
        } else f(m)

      def genNullValue(types: List[Type], isAdtLeaf: Boolean = false): Tree = {
        val tpe = types.head
        val implValueCodec = findImplicitValueCodec(tpe, isAdtLeaf)
        if (implValueCodec.nonEmpty) q"$implValueCodec.nullValue"
        else if (tpe =:= typeOf[String]) q"null"
        else if (tpe =:= definitions.BooleanTpe || tpe =:= typeOf[java.lang.Boolean]) q"false"
        else if (tpe =:= definitions.ByteTpe || tpe =:= typeOf[java.lang.Byte]) q"(0: _root_.scala.Byte)"
        else if (tpe =:= definitions.CharTpe || tpe =:= typeOf[java.lang.Character]) q"'\u0000'"
        else if (tpe =:= definitions.ShortTpe || tpe =:= typeOf[java.lang.Short]) q"(0: _root_.scala.Short)"
        else if (tpe =:= definitions.IntTpe || tpe =:= typeOf[java.lang.Integer]) q"0"
        else if (tpe =:= definitions.LongTpe || tpe =:= typeOf[java.lang.Long]) q"0L"
        else if (tpe =:= definitions.FloatTpe || tpe =:= typeOf[java.lang.Float]) q"0f"
        else if (tpe =:= definitions.DoubleTpe || tpe =:= typeOf[java.lang.Double]) q"0.0"
        else if ({
          checkRecursionInTypes(types)
          isOption(tpe, types.tail)
        }) q"_root_.scala.None"
        else if (isValueClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
          genNewValueClass(tpe, genNullValue(valueClassValueType(tpe) :: types))
        }
        else if (isCollection(tpe)) {
          if (tpe <:< typeOf[mutable.BitSet]) q"new _root_.scala.collection.mutable.BitSet"
          else if (tpe <:< typeOf[collection.BitSet]) withNullValueFor(tpe)(q"_root_.scala.collection.immutable.BitSet.empty")
          else if (tpe <:< typeOf[mutable.LongMap[?]]) q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}]"
          else if (isNonEmptyList(tpe)) q"null"
          else if (tpe <:< typeOf[List[?]] || tpe.typeSymbol == typeOf[Seq[?]].typeSymbol) q"_root_.scala.Nil"
          else if (tpe <:< typeOf[collection.SortedSet[?]]) { // Orderings are resolved per usage, because they can be not initialized yet when codecs are created
            q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}]"
          } else if (tpe <:< typeOf[collection.SortedMap[?, ?]]) {
            q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}, ${typeArg2(tpe)}]"
          } else if (tpe <:< typeOf[immutable.IntMap[?]] || tpe <:< typeOf[immutable.LongMap[?]] ||
            tpe <:< typeOf[immutable.Seq[?]] || tpe <:< typeOf[immutable.Set[?]]) withNullValueFor(tpe) {
            q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}]"
          } else if (tpe <:< typeOf[immutable.Map[?, ?]]) withNullValueFor(tpe) {
            q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}, ${typeArg2(tpe)}]"
          } else if (tpe <:< typeOf[collection.Map[?, ?]]) {
            q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}, ${typeArg2(tpe)}]"
          } else if (tpe <:< typeOf[Iterable[?]]) {
            q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}]"
          } else if (tpe <:< typeOf[Iterator[?]]) {
            if (isScala213) q"${scalaCollectionCompanion(tpe)}.empty[${typeArg1(tpe)}]"
            else q"${scalaCollectionCompanion(tpe)}.empty"
          } else if (tpe <:< typeOf[Array[?]]) withNullValueFor(tpe)(q"new _root_.scala.Array[${typeArg1(tpe)}](0)")
          else q"null.asInstanceOf[$tpe]"
        } else if (isConstType(tpe)) {
          tpe match {
            case ConstantType(Constant(v: String)) => q"$v"
            case ConstantType(Constant(v: Boolean)) => q"$v"
            case ConstantType(Constant(v: Byte)) => q"$v"
            case ConstantType(Constant(v: Char)) => q"$v"
            case ConstantType(Constant(v: Short)) => q"$v"
            case ConstantType(Constant(v: Int)) => q"$v"
            case ConstantType(Constant(v: Long)) => q"$v"
            case ConstantType(Constant(v: Float)) => q"$v"
            case ConstantType(Constant(v: Double)) => q"$v"
            case _ => cannotFindValueCodecError(tpe)
          }
        } else if (tpe.typeSymbol.isModuleClass) genModuleValue(tpe)
        else if (tpe <:< definitions.AnyRefTpe) q"null"
        else q"null.asInstanceOf[$tpe]"
      }

      def genReadNonAbstractScalaClass(types: List[Type], discriminator: Tree): Tree = {
        val tpe = types.head
        val classInfo = getClassInfo(tpe)
        val fields = classInfo.fields
        val mappedNames = fields.map(_.mappedName)
        val readFieldNames =
          if (discriminator.isEmpty) mappedNames
          else cfg.discriminatorFieldName.fold(mappedNames)(mappedNames :+ _)
        checkFieldNameCollisions(tpe, readFieldNames)
        val isMatchedByBytes = readFieldNames.nonEmpty && readFieldNames.forall(!isEncodingRequired(_)) // keys that are written by bytes as is
        val isShortObject = readFieldNames.nonEmpty && readFieldNames.size <= 8 && readFieldNames.foldLeft(0)(_ + _.length) <= 64
        // Fields of non-empty lists are always required because they have no empty value to use for missing fields
        val required: Set[String] = fields.collect {
          case fieldInfo if !(!cfg.requireDefaultFields && fieldInfo.symbol.isParamWithDefault || isOption(fieldInfo.resolvedTpe, types) ||
            (!cfg.requireCollectionFields && isCollection(fieldInfo.resolvedTpe) &&
              !isNonEmptyList(fieldInfo.resolvedTpe))) => fieldInfo.mappedName
        }.toSet
        val withDependentDefaultValues = classInfo.withDependentDefaultValues
        // Dependent default values use values of other fields, so they are set after parsing. A field of a reference
        // type starts with the empty value of its type (`null`, `None`, or an empty collection), or with a non-empty
        // list that its decoder returns for `[]` like a default value. If the field still holds that value after
        // parsing, it was missing, `null`, or empty, and it gets its default value like other fields with defaults.
        // Fields of other types, fields of inlined one value classes that decode JSON `null` by their values, and fields
        // with implicit codecs that can return their empty values for present values, use presence flags instead.
        // Read variables of reference types start from local values that are also passed to decoders as defaults, so a
        // repeated key is parsed like the first one, and the last key wins
        val nullValuesOfDependentDefaultsBuilder = Set.newBuilder[String]
        val nullChecksOfDependentDefaultsBuilder = Set.newBuilder[String]
        val initValsBuilder = Set.newBuilder[String]
        fields.foreach { fieldInfo =>
          val mappedName = fieldInfo.mappedName
          val fTpe = fieldInfo.resolvedTpe
          val isRef = fTpe <:< typeOf[AnyRef]
          if (withDependentDefaultValues(mappedName) && isRef && !isConstType(fTpe) && !isBoxedPrimitive(fTpe) &&
            !isValueClass(fTpe) && findImplicitValueCodec(fTpe).isEmpty &&
            (cfg.useDefaultForNullOrEmpty || !isOption(fTpe, types) && !isCollection(fTpe))) {
            nullValuesOfDependentDefaultsBuilder += mappedName
            // Decoders reject JSON `null` when the empty value is `null`, so it is checked before decoding
            if (!isOption(fTpe, types) && !isCollection(fTpe)) nullChecksOfDependentDefaultsBuilder += mappedName
            initValsBuilder += mappedName
          } else if (!cfg.checkFieldDuplication && isRef) initValsBuilder += mappedName
        }
        val withNullValuesOfDependentDefaults = nullValuesOfDependentDefaultsBuilder.result()
        val withNullChecksOfDependentDefaults = nullChecksOfDependentDefaultsBuilder.result()
        val withInitVals = initValsBuilder.result()

        // Fresh names cannot clash with `_<field>` names of read variables, like `_i_x` for `x` and `i_x` fields
        val initValNames = withInitVals.foldLeft(Map.empty[String, TermName]) { (m, mappedName) =>
          m.updated(mappedName, TermName(c.freshName("_i")))
        }

        def initValName(fieldInfo: FieldInfo): TermName = initValNames(fieldInfo.mappedName)

        val paramVarNum = fields.size
        val lastParamVarIndex = Math.max(0, (paramVarNum - 1) >> 5)
        val lastParamVarBits = -1 >>> -paramVarNum
        val paramVarNames = (0 to lastParamVarIndex).map(i => TermName(s"p$i"))
        val paramVars =
          if (paramVarNum == 0 || required.isEmpty && !cfg.checkFieldDuplication && withDependentDefaultValues.isEmpty) Nil
          else paramVarNames.init.map(n => q"var $n = -1") :+ q"var ${paramVarNames.last} = $lastParamVarBits"
        // Presence flags are updated by the field index before reading of values
        val updatesFlagsByIndex = paramVars.nonEmpty
        // The reference to the array of field names is read from the codec field once before parsing, only if names are
        // used for matching of keys or for errors
        val nsVal =
          if (isMatchedByBytes || isShortObject || cfg.checkFieldDuplication && updatesFlagsByIndex || required.nonEmpty) {
            q"val ns = ${withFieldNamesFor(readFieldNames)}"
          } else EmptyTree
        val checkReqVars =
          if (required.isEmpty) Nil
          else {
            val reqMasks = fields.grouped(32).toArray.map(_.foldLeft(0) {
              var i = -1
              (acc, fieldInfo) =>
                i += 1
                if (required(fieldInfo.mappedName)) acc | 1 << i
                else acc
            })
            paramVarNames.map {
              var i = -1
              n =>
                i += 1
                val m = reqMasks(i)
                val offset = i << 5
                if (m == -1 || (i == lastParamVarIndex && m == lastParamVarBits)) {
                  q"if ($n != 0) in.requiredFieldError(${genFieldName(offset, q"_root_.java.lang.Integer.numberOfTrailingZeros($n)")})"
                } else {
                  q"if (($n & $m) != 0) in.requiredFieldError(${genFieldName(offset, q"_root_.java.lang.Integer.numberOfTrailingZeros($n & $m)")})"
                }
            }
          }
        // Dependent default values are assigned in the order of params for missing fields only, after parsing of all
        // fields. Default values of transient fields are evaluated once in the same order and stored in local values, to
        // pass the same values to the constructor and to default methods of the following parameter lists
        val setDependentDefaultValues = new mutable.ListBuffer[Tree]
        var i = -1
        val argss = genParamValues(classInfo.paramLists, tpe, setDependentDefaultValues, (fieldInfo, reversedArgss) => {
          i += 1
          if (withDependentDefaultValues(fieldInfo.mappedName)) {
            val isMissing =
              if (withNullValuesOfDependentDefaults(fieldInfo.mappedName)) {
                q"${fieldInfo.tmpName} eq ${initValName(fieldInfo)}"
              } else q"(${paramVarNames(i >> 5)} & ${1 << i}) != 0"
            setDependentDefaultValues +=
              q"if ($isMissing) ${fieldInfo.tmpName} = ${genDefaultValue(fieldInfo, reversedArgss).get}"
          }
          q"${fieldInfo.tmpName}"
        })
        val construct = genNew(classInfo, argss)
        val readVars = new mutable.ListBuffer[Tree]
        fields.foreach { fieldInfo =>
          val fTpe = fieldInfo.resolvedTpe
          val initVal =
            if (withNullValuesOfDependentDefaults(fieldInfo.mappedName) && isNonEmptyList(fTpe)) {
              val tpe1 = typeArg1(fTpe)
              q"new _root_.scala.collection.immutable.::[$tpe1](null.asInstanceOf[$tpe1], _root_.scala.Nil)"
            } else {
              if (withDependentDefaultValues(fieldInfo.mappedName)) None
              else fieldInfo.defaultValue
            }.getOrElse(genNullValue(fTpe :: types))
          if (withInitVals(fieldInfo.mappedName)) {
            val name = initValName(fieldInfo)
            readVars += q"val $name: $fTpe = $initVal"
            readVars += q"var ${fieldInfo.tmpName}: $fTpe = $name"
          } else readVars += q"var ${fieldInfo.tmpName}: $fTpe = $initVal"
        }
        val readFields =
          if (discriminator.isEmpty) fields
          else cfg.discriminatorFieldName.fold(fields)(n => fields :+ new FieldInfo(null, n, null, null, null, null, false, true))

        val readFieldIndices = readFields.foldLeft(Map.empty[String, Int])((m, fi) => m.updated(fi.mappedName, m.size))

        def genReadValue(fieldInfo: FieldInfo): Tree =
          if (discriminator.nonEmpty && cfg.discriminatorFieldName.contains(fieldInfo.mappedName)) discriminator
          else {
            val fTpe = fieldInfo.resolvedTpe
            val allTypes = fTpe :: types
            // Default values of option and collection fields are used for missing fields only
            val default =
              if (!cfg.useDefaultForNullOrEmpty && fieldInfo.defaultValue.isDefined &&
                (isOption(fTpe, types) || isCollection(fTpe))) genNullValue(allTypes)
              else if (withInitVals(fieldInfo.mappedName)) q"${initValName(fieldInfo)}"
              else q"${fieldInfo.tmpName}"
            val readVal = q"${fieldInfo.tmpName} = ${genReadVal(allTypes, default, fieldInfo.isStringified, EmptyTree)}"
            if (withNullChecksOfDependentDefaults(fieldInfo.mappedName)) {
              q"""if (in.isNextToken('n')) {
                    in.readNullOrError((), "expected value or null")
                    ${fieldInfo.tmpName} = ${initValName(fieldInfo)}
                  } else {
                    in.rollbackToken()
                    $readVal
                  }"""
            } else readVal
          }

        // The variable with presence flags is selected by the field index divided by 32, while shifts use only 5 lower
        // bits of the index
        val updateFlags =
          if (!updatesFlagsByIndex) EmptyTree
          else {
            val updates = paramVarNames.map { n =>
              if (cfg.checkFieldDuplication) {
                q"""if (($n & m) == 0) in.duplicatedKeyError(ns(i))
                    $n ^= m"""
              } else q"$n &= ~m"
            }
            val update =
              if (updates.size == 1) updates.head
              else {
                val cases = updates.map {
                  var j = -1
                  u =>
                    j += 1
                    if (j == lastParamVarIndex) cq"_ => $u"
                    else cq"$j => $u"
                }
                q"""((i >> 5): @_root_.scala.annotation.switch) match {
                      case ..$cases
                    }"""
              }
            q"""if (i < $paramVarNum) {
                  val m = 1 << i
                  $update
                }"""
          }

        // Sets `i` to an index of the field for the key in the internal char buffer, or to the number of keys for
        // unexpected ones. Keys of short objects are searched cyclically from the expected key at `i` to skip missing
        // optional fields faster. If the key was not matched by bytes with the expected one, the search starts from the
        // next key and the expected key is compared last (escaped keys are not matched by bytes). Keys of other objects
        // are searched by hash codes. For objects with more than 64 keys it is done in a separate method, because HotSpot
        // doesn't compile methods that exceed 8000 bytes of bytecode, while keys in the expected order don't need the
        // search at all
        val findFieldIndex = {
          val num = readFields.size
          if (readFields.isEmpty) q"i = $num"
          else if (isShortObject) {
            if (isMatchedByBytes) {
              q"""if (l >= 0) {
                    while ({
                      i += 1
                      if (i >= $num) i = 0
                      !in.isCharBufEqualsTo(l, ns(i)) && (i != s || { i = $num; false })
                    }) ()
                  }"""
            } else {
              q"""while (!in.isCharBufEqualsTo(l, ns(i)) && {
                    i += 1
                    if (i >= $num) i = 0
                    i != s || { i = $num; false }
                  }) ()"""
            }
          } else {
            def genSearch(default: Tree, found: Int => Tree): Tree = {
              val hashCode = (fi: FieldInfo) => JsonReader.toHashCode(fi.mappedName.toCharArray, fi.mappedName.length)
              val cases = groupByOrdered(readFields)(hashCode).map { case (hash, fs) =>
                cq"$hash => ${fs.foldRight(default) { (fieldInfo, acc) =>
                  q"if (in.isCharBufEqualsTo(l, ${fieldInfo.mappedName})) ${found(readFieldIndices(fieldInfo.mappedName))} else $acc"
                }}"
              } :+ cq"_ => $default"
              q"""(in.charBufToHashCode(l): @_root_.scala.annotation.switch) match {
                    case ..$cases
                  }"""
            }

            val setIndex =
              if (readFields.size <= 64) {
                q"""i = $num
                    ${genSearch(q"()", i => q"i = $i")}"""
              } else {
                val name = TermName(c.freshName("k"))
                trees += q"private[this] def $name(in: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonReader, l: _root_.scala.Int): _root_.scala.Int = ${genSearch(q"$num", i => q"$i")}"
                q"i = $name(in, l)"
              }
            if (isMatchedByBytes) q"if (l >= 0) $setIndex"
            else setIndex
          }
        }

        val readFields_ = {
          // After skipping of an unexpected key the next expected key stays the same: `s + num - 1` turns to `s` on the
          // next iteration
          val handleUnexpectedField =
            if (!cfg.skipUnexpectedFields || readFields.isEmpty) unexpectedFieldHandler
            else q"$unexpectedFieldHandler; i = s + ${readFields.size - 1}"
          // Folding from right preserves the order of codec generation and reporting of compile-time errors
          val cases = readFields.foldRight(cq"_ => $handleUnexpectedField" :: Nil) { (fieldInfo, acc) =>
            cq"${readFieldIndices(fieldInfo.mappedName)} => ${genReadValue(fieldInfo)}" :: acc
          }
          q"""$updateFlags
              (i: @_root_.scala.annotation.switch) match {
                case ..$cases
              }"""
        }
        // Keys are expected in the order of writing: the discriminator (the last in the array) first, then fields in the
        // order of definition. The next expected key after the last one is the first key, so that `i` is always a valid
        // index of the expected key
        val readFieldsLoop =
          // Without fields any key is unexpected, so the loop is not generated to avoid 'dead code following this
          // construct' warnings
          if (readFields.isEmpty && !cfg.skipUnexpectedFields) q"in.unexpectedKeyError(in.readKeyAsCharBuf())"
          else {
            // The length of the key `l` is not used when there are no fields and unexpected keys are skipped, and the
            // index of the expected key `s` is used only for the cyclic search and for skipping of unexpected keys
            val readKey = {
              val readKeyAsCharBuf =
                if (isMatchedByBytes) q"in.readKeyAsCharBufOrNonEscapedAsciiMatch(ns(i))"
                else q"in.readKeyAsCharBuf()"
              // assign to _ to skip 'unused value of type Int' warnings
              if (readFields.isEmpty) q"val _ = $readKeyAsCharBuf" :: Nil
              else if (isShortObject || cfg.skipUnexpectedFields) q"val l = $readKeyAsCharBuf" :: q"val s = i" :: Nil
              else q"val l = $readKeyAsCharBuf" :: Nil
            }
            val next =
              q"""i += 1
                  if (i >= ${readFields.size}) i -= ${readFields.size}"""
            q"""var i = -1
                while (i < 0 || in.isNextToken(',')) {
                  ${
                    // The discriminator key at the last index is expected first
                    if (readFields.size > paramVarNum) q"if (i < 0) i = $paramVarNum else { ..$next }"
                    else q"{ ..$next }"
                  }
                  ..$readKey
                  $findFieldIndex
                  $readFields_
                }
                if (!in.isCurrentToken('}')) in.objectEndOrCommaError()"""
          }
        val discriminatorVar =
          if (discriminator.isEmpty || cfg.discriminatorFieldName.isEmpty || !cfg.checkFieldDuplication) EmptyTree
          else q"var pd = true"
        q"""if (in.isNextToken('{')) {
              $nsVal
              ..$readVars
              ..$paramVars
              ..$discriminatorVar
              if (!in.isNextToken('}')) {
                in.rollbackToken()
                $readFieldsLoop
              }
              ..$checkReqVars
              ..${setDependentDefaultValues.toList}
              $construct
            } else in.readNullOrTokenError(default, '{')"""
      }

      def genReadNumber(isStringified: Boolean, readString: Tree, readNumber: Tree): Tree =
        if (cfg.allowStringifiedNumbers) {
          q"""if (in.isNextToken('"')) {
                in.rollbackToken()
                $readString
              } else {
                in.rollbackToken()
                $readNumber
              }"""
        } else if (isStringified) readString
        else readNumber

      def genReadAnyNumber(isStringified: Boolean, digitsLimit: Int): Tree =
        genReadNumber(isStringified,
          q"in.readStringAsNumber(null, _root_.java.math.MathContext.UNLIMITED, ${cfg.bigDecimalScaleLimit}, $digitsLimit)",
          q"in.readNumber(null, _root_.java.math.MathContext.UNLIMITED, ${cfg.bigDecimalScaleLimit}, $digitsLimit)")

      def genReadInteger(tpe: Type, zero: Tree, isStringified: Boolean, readString: Tree, readNumber: Tree,
                         fromLong: (Tree, String) => Tree): Tree =
        if (cfg.allowDecimalNotationForIntegers) {
          // Decoding methods are never generated for primitive types, so their keys are free to use here
          withDecoderFor(DecoderMethodKey(tpe, isStringified, EmptyTree), zero) {
            val msg = s"value is too large for ${tpe.typeSymbol.name.decodedName.toString.toLowerCase}"
            q"""${genReadAnyNumber(isStringified, cfg.bigDecimalDigitsLimit)} match {
                  case l: _root_.java.lang.Long => ${fromLong(q"l.longValue", msg)}
                  case bd: _root_.java.math.BigDecimal =>
                    if (bd.signum == 0) $zero
                    else {
                      if (bd.precision - bd.scale > 19) in.decodeError($msg)
                      ${fromLong(q"""try bd.longValueExact catch {
                        case _: _root_.java.lang.ArithmeticException =>
                          // Trailing zeros are stripped on the error path only to distinguish fractions from overflows
                          in.decodeError(if (bd.stripTrailingZeros.scale > 0) "illegal number" else $msg)
                      }""", msg)}
                    }
                  case bi: _root_.java.math.BigInteger =>
                    if (bi.bitLength > 63) in.decodeError($msg)
                    ${fromLong(q"bi.longValue", msg)}
                  case _ => in.decodeError($msg)
                }"""
          }
        } else genReadNumber(isStringified, readString, readNumber)

      def genReadByteValue(isStringified: Boolean): Tree =
        genReadInteger(definitions.ByteTpe, q"(0: _root_.scala.Byte)", isStringified, q"in.readStringAsByte()",
          q"in.readByte()", (x, msg) => q"{ val v = $x; if (v.toByte != v) in.decodeError($msg); v.toByte }")

      def genReadShortValue(isStringified: Boolean): Tree =
        genReadInteger(definitions.ShortTpe, q"(0: _root_.scala.Short)", isStringified, q"in.readStringAsShort()",
          q"in.readShort()", (x, msg) => q"{ val v = $x; if (v.toShort != v) in.decodeError($msg); v.toShort }")

      def genReadIntValue(isStringified: Boolean): Tree =
        genReadInteger(definitions.IntTpe, q"0", isStringified, q"in.readStringAsInt()", q"in.readInt()",
          (x, msg) => q"{ val v = $x; if (v.toInt != v) in.decodeError($msg); v.toInt }")

      def genReadLongValue(isStringified: Boolean): Tree =
        genReadInteger(definitions.LongTpe, q"0L", isStringified, q"in.readStringAsLong()", q"in.readLong()",
          (x, _) => x)

      def genReadBigInt(isStringified: Boolean, default: Tree): Tree =
        if (cfg.allowDecimalNotationForIntegers) {
          withDecoderFor(DecoderMethodKey(typeOf[BigInt], isStringified, EmptyTree), default) {
            q"""if (in.isNextToken('n')) in.readNullOrError(default, "illegal number")
                else {
                  in.rollbackToken()
                  ${genReadAnyNumber(isStringified, cfg.bigIntDigitsLimit)} match {
                    case l: _root_.java.lang.Long => _root_.scala.math.BigInt(l.longValue)
                    case bi: _root_.java.math.BigInteger => new _root_.scala.math.BigInt(bi)
                    case bd: _root_.java.math.BigDecimal =>
                      if (bd.signum == 0) _root_.scala.math.BigInt(0)
                      else {
                        if (bd.stripTrailingZeros.scale > 0) in.decodeError("illegal number")
                        if (bd.precision - bd.scale >= ${cfg.bigIntDigitsLimit}) {
                          in.decodeError("value exceeds limit for number of digits")
                        }
                        new _root_.scala.math.BigInt(bd.toBigIntegerExact)
                      }
                  }
                }"""
          }
        } else {
          genReadNumber(isStringified, q"in.readStringAsBigInt($default, ${cfg.bigIntDigitsLimit})",
            q"in.readBigInt($default, ${cfg.bigIntDigitsLimit})")
        }

      def genReadConstType(tpe: c.universe.Type, isStringified: Boolean): Tree = {
        def genReadConstNumber(v: Any, readVal: Tree): Tree = {
          val msg = if (isStringified) "expected value: \"" + v + '"' else s"expected value: $v"
          val c = Literal(Constant(v))
          q"""if ($readVal != $c) in.decodeError($msg); $c"""
        }

        tpe match {
        case ConstantType(Constant(v: String)) =>
          q"""if (!in.isCharBufEqualsTo(in.readStringAsCharBuf(), $v)) in.decodeError(${"expected value: \"" + v + '"'}); $v"""
        case ConstantType(Constant(v: Boolean)) =>
          if (isStringified) q"""if (in.readStringAsBoolean() != $v) in.decodeError(${"expected value: \"" + v + '"'}); $v"""
          else q"""if (in.readBoolean() != $v) in.decodeError(${s"expected value: $v"}); $v"""
        case ConstantType(Constant(v: Byte)) => genReadConstNumber(v, genReadByteValue(isStringified))
        case ConstantType(Constant(v: Char)) =>
          q"""if (in.readChar() != $v) in.decodeError(${"expected value: \"" + v + '"'}); $v"""
        case ConstantType(Constant(v: Short)) => genReadConstNumber(v, genReadShortValue(isStringified))
        case ConstantType(Constant(v: Int)) => genReadConstNumber(v, genReadIntValue(isStringified))
        case ConstantType(Constant(v: Long)) => genReadConstNumber(v, genReadLongValue(isStringified))
        case ConstantType(Constant(v: Float)) => genReadConstNumber(v, genReadNumber(isStringified, q"in.readStringAsFloat()", q"in.readFloat()"))
        case ConstantType(Constant(v: Double)) => genReadConstNumber(v, genReadNumber(isStringified, q"in.readStringAsDouble()", q"in.readDouble()"))
        case _ => cannotFindValueCodecError(tpe)
        }
      }

      def genReadValForGrowable(types: List[Type], isStringified: Boolean): Tree =
          if (isScala213) q"x.addOne(${genReadVal(types, genNullValue(types), isStringified, EmptyTree)})"
          else q"x += ${genReadVal(types, genNullValue(types), isStringified, EmptyTree)}"

      def genReadVal(types: List[Type], default: Tree, isStringified: Boolean, discriminator: Tree,
                     isAdtLeaf: Boolean = false): Tree = {
        val tpe = types.head
        val implValueCodec = findImplicitValueCodec(tpe, isAdtLeaf)
        if (implValueCodec.nonEmpty) q"$implValueCodec.decodeValue(in, $default)"
        else if (tpe =:= typeOf[String]) q"in.readString($default)"
        else if (tpe =:= definitions.BooleanTpe || tpe =:= typeOf[java.lang.Boolean]) {
          if (isStringified) q"in.readStringAsBoolean()"
          else q"in.readBoolean()"
        } else if (tpe =:= definitions.ByteTpe || tpe =:= typeOf[java.lang.Byte]) {
          genReadByteValue(isStringified)
        } else if (tpe =:= definitions.CharTpe || tpe =:= typeOf[java.lang.Character]) q"in.readChar()"
        else if (tpe =:= definitions.ShortTpe || tpe =:= typeOf[java.lang.Short]) {
          genReadShortValue(isStringified)
        } else if (tpe =:= definitions.IntTpe || tpe =:= typeOf[java.lang.Integer]) {
          genReadIntValue(isStringified)
        } else if (tpe =:= definitions.LongTpe || tpe =:= typeOf[java.lang.Long]) {
          genReadLongValue(isStringified)
        } else if (tpe =:= definitions.FloatTpe || tpe =:= typeOf[java.lang.Float]) {
          genReadNumber(isStringified, q"in.readStringAsFloat()", q"in.readFloat()")
        } else if (tpe =:= definitions.DoubleTpe || tpe =:= typeOf[java.lang.Double]) {
          genReadNumber(isStringified, q"in.readStringAsDouble()", q"in.readDouble()")
        } else if (tpe =:= typeOf[BigInt]) {
          genReadBigInt(isStringified, default)
        } else if (tpe =:= typeOf[BigDecimal]) {
          val mc = withMathContextFor(cfg.bigDecimalPrecision)
          genReadNumber(isStringified,
            q"in.readStringAsBigDecimal($default, $mc, ${cfg.bigDecimalScaleLimit}, ${cfg.bigDecimalDigitsLimit})",
            q"in.readBigDecimal($default, $mc, ${cfg.bigDecimalScaleLimit}, ${cfg.bigDecimalDigitsLimit})")
        } else if (tpe =:= typeOf[java.util.UUID]) q"in.readUUID($default)"
        else if (tpe =:= typeOf[Duration]) q"in.readDuration($default)"
        else if (tpe =:= typeOf[Instant]) q"in.readInstant($default)"
        else if (tpe =:= typeOf[LocalDate]) q"in.readLocalDate($default)"
        else if (tpe =:= typeOf[LocalDateTime]) q"in.readLocalDateTime($default)"
        else if (tpe =:= typeOf[LocalTime]) q"in.readLocalTime($default)"
        else if (tpe =:= typeOf[MonthDay]) q"in.readMonthDay($default)"
        else if (tpe =:= typeOf[OffsetDateTime]) q"in.readOffsetDateTime($default)"
        else if (tpe =:= typeOf[OffsetTime]) q"in.readOffsetTime($default)"
        else if (tpe =:= typeOf[Period]) q"in.readPeriod($default)"
        else if (tpe =:= typeOf[Year]) q"in.readYear($default)"
        else if (tpe =:= typeOf[YearMonth]) q"in.readYearMonth($default)"
        else if (tpe =:= typeOf[ZonedDateTime]) q"in.readZonedDateTime($default)"
        else if (tpe =:= typeOf[ZoneId]) q"in.readZoneId($default)"
        else if (tpe =:= typeOf[ZoneOffset]) q"in.readZoneOffset($default)"
        else if ({
          checkRecursionInTypes(types)
          isOption(tpe, types.tail)
        }) withOptionalDecoderFor(types, isStringified, default) { default =>
          val tpe1 = typeArg1(tpe)
          val types1 = tpe1 :: types
          val nullValue =
            if (cfg.skipNestedOptionValues && cfg.distinguishNullAndMissingNestedOptions &&
              tpe <:< typeOf[Option[Option[?]]]) q"new _root_.scala.Some(_root_.scala.None)"
            else default
          q"""if (in.isNextToken('n')) in.readNullOrError($nullValue, "expected value or null")
              else {
                in.rollbackToken()
                new _root_.scala.Some(${genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)})
              }"""
        } else if (isValueClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
          val tpe1 = valueClassValueType(tpe)
          val types1 = tpe1 :: types
          genNewValueClass(tpe, genReadVal(types1, genNullValue(types1), isStringified, EmptyTree))
        } else {
          val isColl = isCollection(tpe)
          val methodKey = new DecoderMethodKey(tpe, isStringified && isStringifiable(tpe), discriminator)
          if (isColl) {
            if (tpe <:< typeOf[Array[?]] || isImmutableArraySeq(tpe) || isMutableArraySeq(tpe)) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val types1 = tpe1 :: types
              val requiresArrayCopy = tpe1.typeArgs.nonEmpty || isValueClass(tpe1) || isConstType(tpe1)
              val growArray =
                if (requiresArrayCopy) {
                  q"""l <<= 1
                      val x1 = new Array[$tpe1](l)
                      _root_.java.lang.System.arraycopy(x, 0, x1, 0, i)
                      x1"""
                } else {
                  q"""l <<= 1
                      _root_.java.util.Arrays.copyOf(x, l)"""
                }
              val shrinkArray =
                if (requiresArrayCopy) {
                  q"""val x1 = new Array[$tpe1](i)
                      _root_.java.lang.System.arraycopy(x, 0, x1, 0, i)
                      x1"""
                } else q"_root_.java.util.Arrays.copyOf(x, i)"
              genReadArray(
                q"""var l = 8
                    var x = new Array[$tpe1](l)
                    var i = 0""",
                q"""if (i == l) x = $growArray
                    x(i) = ${genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)}
                    i += 1""",
                {
                  if (isImmutableArraySeq(tpe)) {
                    q"""if (i != l) x = $shrinkArray
                        _root_.scala.collection.immutable.ArraySeq.unsafeWrapArray[$tpe1](x)"""
                  } else if (isMutableArraySeq(tpe)) {
                    q"""if (i != l) x = $shrinkArray
                        _root_.scala.collection.mutable.ArraySeq.make[$tpe1](x)"""
                  } else {
                    q"""if (i != l) x = $shrinkArray
                        x"""
                  }
                })
            } else if (tpe <:< typeOf[immutable.IntMap[?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val types1 = tpe1 :: types
              val readVal = genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)
              val readKey =
                if (!cfg.mapAsArray) q"in.readKeyAsInt()"
                else genReadIntValue(isStringified)
              genReadIntMap(tpe1, withNullValueFor(tpe)(q"${scalaCollectionCompanion(tpe)}.empty[$tpe1]"), readKey, readVal)
            } else if (tpe <:< typeOf[mutable.LongMap[?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val types1 = tpe1 :: types
              val newBuilder = q"{ val x = ${scalaCollectionCompanion(tpe)}.empty[$tpe1] }"
              val readVal = genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)
              if (cfg.mapAsArray) {
                val readKey =
                  genReadLongValue(isStringified)
                genReadMapAsArray(newBuilder,
                  q"x.update($readKey, { if (in.isNextToken(',')) $readVal else in.commaError() })")
              } else genReadMap(newBuilder, q"x.update(in.readKeyAsLong(), $readVal)")
            } else if (tpe <:< typeOf[immutable.LongMap[?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val types1 = tpe1 :: types
              val readVal = genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)
              val readKey =
                if (!cfg.mapAsArray) q"in.readKeyAsLong()"
                else genReadLongValue(isStringified)
              genReadLongMap(tpe1, withNullValueFor(tpe)(q"${scalaCollectionCompanion(tpe)}.empty[$tpe1]"), readKey, readVal)
            } else if (tpe <:< typeOf[mutable.Map[?, ?]] || isCollisionProofHashMap(tpe)) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val tpe2 = typeArg2(tpe)
              val types1 = tpe1 :: types
              val types2 = tpe2 :: types
              val newBuilder = q"{ val x = ${scalaCollectionCompanion(tpe)}.empty[$tpe1, $tpe2] }"
              val readVal2 = genReadVal(types2, genNullValue(types2), isStringified, EmptyTree)
              if (cfg.mapAsArray) {
                val readVal1 = genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)
                genReadMapAsArray(newBuilder, q"x.update($readVal1, { if (in.isNextToken(',')) $readVal2 else in.commaError() })")
              } else genReadMap(newBuilder, q"x.update(${genReadKey(types1)}, $readVal2)")
            } else if (tpe <:< typeOf[collection.Map[?, ?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val tpe2 = typeArg2(tpe)
              val types1 = tpe1 :: types
              val types2 = tpe2 :: types
              val newBuilder = q"{ val x = ${scalaCollectionCompanion(tpe)}.newBuilder[$tpe1, $tpe2] }"
              val readVal2 = genReadVal(types2, genNullValue(types2), isStringified, EmptyTree)
              if (cfg.mapAsArray) {
                val readVal1 = genReadVal(types1, genNullValue(types1), isStringified, EmptyTree)
                val readKV =
                  if (isScala213) q"x.addOne(new _root_.scala.Tuple2($readVal1, { if (in.isNextToken(',')) $readVal2 else in.commaError() }))"
                  else q"x += new _root_.scala.Tuple2($readVal1, { if (in.isNextToken(',')) $readVal2 else in.commaError() })"
                genReadMapAsArray(newBuilder, readKV, q"x.result()")
              } else {
                val readKey = genReadKey(types1)
                val readKV =
                  if (isScala213) q"x.addOne(new _root_.scala.Tuple2($readKey, $readVal2))"
                  else q"x += new _root_.scala.Tuple2($readKey, $readVal2)"
                genReadMap(newBuilder, readKV, q"x.result()")
              }
            } else if (tpe <:< typeOf[BitSet]) withDecoderFor(methodKey, default) {
              val readVal =
                genReadIntValue(isStringified)
              genReadArray(q"var x = new _root_.scala.Array[Long](2)",
                q"""val v = $readVal
                    if (v < 0 || v >= ${cfg.bitSetValueLimit}) in.decodeError("illegal value for bit set")
                    val i = v >>> 6
                    if (i >= x.length) x = _root_.java.util.Arrays.copyOf(x, _root_.java.lang.Integer.highestOneBit(i) << 1)
                    x(i) = x(i) | 1L << v""",
                if (tpe <:< typeOf[mutable.BitSet]) q"_root_.scala.collection.mutable.BitSet.fromBitMaskNoCopy(x)"
                else q"_root_.scala.collection.immutable.BitSet.fromBitMaskNoCopy(x)")
            } else if (tpe <:< typeOf[mutable.Set[?] with mutable.Builder[?, ?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              genReadSet(q"{ val x = ${scalaCollectionCompanion(tpe)}.empty[$tpe1] }",
                genReadValForGrowable(tpe1 :: types, isStringified))
            } else if (tpe <:< typeOf[collection.Set[?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              genReadSet(q"{ val x = ${scalaCollectionCompanion(tpe)}.newBuilder[$tpe1] }",
                genReadValForGrowable(tpe1 :: types, isStringified), q"x.result()")
            } else if (isNonEmptyList(tpe)) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              val readVal = genReadValForGrowable(tpe1 :: types, isStringified)
              q"""if (in.isNextToken('[')) {
                    if (in.isNextToken(']')) {
                      if (default ne null) default
                      else in.decodeError("expected non-empty JSON array")
                    } else {
                      in.rollbackToken()
                      val x = new _root_.scala.collection.mutable.ListBuffer[$tpe1]
                      while ({
                        ..$readVal
                        in.isNextToken(',')
                      }) ()
                      if (in.isCurrentToken(']')) x.toList.asInstanceOf[_root_.scala.collection.immutable.::[$tpe1]]
                      else in.arrayEndOrCommaError()
                    }
                  } else {
                    if (default ne null) ${genReadNullOrTokenError(q"'['")}
                    else in.decodeError("expected non-empty JSON array")
                  }"""
            } else if (tpe <:< typeOf[List[?]] || tpe.typeSymbol == typeOf[Seq[?]].typeSymbol) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              genReadArray(q"{ val x = new _root_.scala.collection.mutable.ListBuffer[$tpe1] }",
                genReadValForGrowable(tpe1 :: types, isStringified), q"x.toList")
            } else if (tpe <:< typeOf[Vector[?]] || tpe.typeSymbol == typeOf[IndexedSeq[?]].typeSymbol) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              genReadArray(q"{ val x = new _root_.scala.collection.immutable.VectorBuilder[$tpe1] }",
                genReadValForGrowable(tpe1 :: types, isStringified), q"x.result()")
            } else if (tpe <:< typeOf[mutable.Iterable[?] with mutable.Builder[?, ?]] &&
                !(tpe <:< typeOf[mutable.ArrayStack[?]])) withDecoderFor(methodKey, default) { //ArrayStack uses 'push' for '+=' in Scala 2.12.x
              val tpe1 = typeArg1(tpe)
              genReadArray(q"{ val x = ${scalaCollectionCompanion(tpe)}.empty[$tpe1] }",
                genReadValForGrowable(tpe1 :: types, isStringified))
            } else if (tpe <:< typeOf[Iterable[?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              genReadArray(q"{ val x = ${scalaCollectionCompanion(tpe)}.newBuilder[$tpe1] }",
                genReadValForGrowable(tpe1 :: types, isStringified), q"x.result()")
            } else if (tpe <:< typeOf[Iterator[?]]) withDecoderFor(methodKey, default) {
              val tpe1 = typeArg1(tpe)
              genReadArray({
                if (isScala213) q"{ val x = ${scalaCollectionCompanion(tpe)}.newBuilder[$tpe1] }"
                else q"{ val x = Seq.newBuilder[$tpe1] }"
              }, genReadValForGrowable(tpe1 :: types, isStringified), {
                if (isScala213) q"x.result()"
                else q"x.result().iterator"
              })
            } else cannotFindValueCodecError(tpe)
          } else if (tpe <:< typeOf[Enumeration#Value] &&
              checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default) {
            val el = withScalaEnumLookupFor(tpe)
            if (cfg.useScalaEnumValueId) {
              if (isStringified) {
                q"""if (in.isNextToken('"')) {
                      in.rollbackToken()
                      val i = in.readStringAsInt()
                      val x = $el(i)
                      if (x eq null) in.enumValueError(i.toString)
                      x
                    } else in.readNullOrTokenError(default, '"')"""
              } else {
                q"""val t = in.nextToken()
                    if ((t >= '0' && t <= '9') || t == '-') {
                      in.rollbackToken()
                      val i = in.readInt()
                      val x = $el(i)
                      if (x eq null) in.decodeError("illegal enum value " + i)
                      x
                    } else in.readNullOrError(default, "expected digit")"""
              }
            } else {
              q"""if (in.isNextToken('"')) {
                    in.rollbackToken()
                    val l = in.readStringAsCharBuf()
                    val x = $el(in, l)
                    if (x eq null) in.enumValueError(l)
                    x
                  } else in.readNullOrTokenError(default, '"')"""
            }
          } else if (isJavaEnum(tpe) &&
              checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default) {
            q"""if (in.isNextToken('"')) {
                  in.rollbackToken()
                  val l = in.readStringAsCharBuf()
                  ${genReadEnumValue(getJavaEnumInfo(tpe), q"in.enumValueError(l)")}
                } else in.readNullOrTokenError(default, '"')"""
          } else if (isTuple(tpe)) withDecoderFor(methodKey, default) {
            val indexedTypes = typeArgs(tpe)
            val readFields = indexedTypes.map {
              var i = 0
              fTpe =>
                i += 1
                val allTypes = fTpe :: types
                val readVal = genReadVal(allTypes, genNullValue(allTypes), isStringified, EmptyTree)
                if (i == 1) q"val _1: $fTpe = $readVal"
                else {
                  q"""val ${TermName(s"_$i")}: $fTpe =
                        if (in.isNextToken(',')) $readVal
                        else in.commaError()"""
                }
            }
            val params = (1 to indexedTypes.length).map(i => TermName(s"_$i"))
            q"""if (in.isNextToken('[')) {
                  ..$readFields
                  if (in.isNextToken(']')) new $tpe(..$params)
                  else in.arrayEndError()
                } else in.readNullOrTokenError(default, '[')"""
          } else if (tpe.typeSymbol.isModuleClass && checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default) {
            q"""if (in.isNextToken('{')) {
                  in.rollbackToken()
                  in.skip()
                  ${genModuleValue(tpe)}
                } else in.readNullOrTokenError(default, '{')"""
          } else if (isSealedClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) withDecoderFor(methodKey, default) {
            val leafClasses = adtLeafClasses(tpe)
            val discriminatorError = cfg.discriminatorFieldName
              .fold(q"in.discriminatorError()")(n => q"in.discriminatorValueError($n)")

            def genReadLeafClass(subTpe: Type): Tree =
              if (subTpe =:= tpe) genReadNonAbstractScalaClass(types, skipDiscriminatorField)
              else {
                val allTypes = subTpe :: types
                genReadVal(allTypes, genNullValue(allTypes, isAdtLeaf = true), isStringified, skipDiscriminatorField, isAdtLeaf = true)
              }

            def genReadSubclass(subTpe: Type): Tree =
              if (cfg.discriminatorFieldName.isDefined) {
                q"""in.rollbackToMark()
                    ..${genReadLeafClass(subTpe)}"""
              } else if (!cfg.circeLikeObjectEncoding && subTpe.typeSymbol.isModuleClass) {
                genModuleValue(subTpe)
              } else genReadLeafClass(subTpe)

            def genReadCollisions(subTpes: collection.Seq[Type]): Tree =
              subTpes.foldRight(discriminatorError) { (subTpe, acc) =>
                q"if (in.isCharBufEqualsTo(l, ${discriminatorValue(subTpe)})) ${genReadSubclass(subTpe)} else $acc"
              }

            def genReadCollisionsWithReturn(subTpes: collection.Seq[Type]): Tree = {
              val checkNameAndReturnValues = subTpes.map { subTpe =>
                q"if (in.isCharBufEqualsTo(l, ${discriminatorValue(subTpe)})) return ${genReadSubclass(subTpe)}"
              }
              q"..$checkNameAndReturnValues"
            }

            // When `useReturn` is `true` successfully parsed values are returned from the enclosing decoding method,
            // so the discriminator error is thrown only once after the switch
            def genReadSubclassesBlock(leafClasses: collection.Seq[Type], useReturn: Boolean): Tree =
              if (leafClasses.size <= 8 && leafClasses.foldLeft(0)(_ + discriminatorValue(_).length) <= 64) {
                genReadCollisions(leafClasses)
              } else {
                val hashCode = (t: Type) => {
                  val cs = discriminatorValue(t).toCharArray
                  JsonReader.toHashCode(cs, cs.length)
                }
                val cases = groupByOrdered(leafClasses)(hashCode).map { case (hash, ts) =>
                  val checkNameAndReadValue = if (useReturn) genReadCollisionsWithReturn(ts) else genReadCollisions(ts)
                  cq"$hash => $checkNameAndReadValue"
                }
                if (useReturn) {
                  q"""(in.charBufToHashCode(l): @_root_.scala.annotation.switch) match {
                        case ..$cases
                        case _ =>
                      }
                      $discriminatorError"""
                } else {
                  q"""(in.charBufToHashCode(l): @_root_.scala.annotation.switch) match {
                        case ..$cases
                        case _ => $discriminatorError
                      }"""
                }
              }

            checkDiscriminatorValueCollisions(tpe, leafClasses.map(discriminatorValue))
            cfg.discriminatorFieldName match {
              case None =>
                val (leafModuleClasses, leafCaseClasses) =
                  leafClasses.partition(!cfg.circeLikeObjectEncoding && _.typeSymbol.isModuleClass)
                if (leafModuleClasses.nonEmpty && leafCaseClasses.nonEmpty) {
                  q"""if (in.isNextToken('"')) {
                        in.rollbackToken()
                        val l = in.readStringAsCharBuf()
                        ${genReadSubclassesBlock(leafModuleClasses, true)}
                      } else if (in.isCurrentToken('{')) {
                        val l = in.readKeyAsCharBuf()
                        val r = ${genReadSubclassesBlock(leafCaseClasses, false)}
                        if (in.isNextToken('}')) r
                        else in.objectEndOrCommaError()
                      } else {
                        val m =
                          if (default == null) "expected '\"' or '{'"
                          else "expected '\"' or '{' or null"
                        in.readNullOrError(default, m)
                      }"""
                } else if (leafCaseClasses.nonEmpty) {
                  q"""if (in.isNextToken('{')) {
                        val l = in.readKeyAsCharBuf()
                        val r = ${genReadSubclassesBlock(leafCaseClasses, false)}
                        if (in.isNextToken('}')) r
                        else in.objectEndOrCommaError()
                      } else in.readNullOrTokenError(default, '{')"""
                } else {
                  q"""if (in.isNextToken('"')) {
                        in.rollbackToken()
                        val l = in.readStringAsCharBuf()
                        ${genReadSubclassesBlock(leafModuleClasses, true)}
                      } else in.readNullOrTokenError(default, '"')"""
                }
              case Some(discrFieldName) =>
                if (cfg.requireDiscriminatorFirst) {
                  q"""in.setMark()
                      if (in.isNextToken('{')) {
                        if (${genIsExpectedKey(discrFieldName)}) {
                          val l = in.readStringAsCharBuf()
                          ..${genReadSubclassesBlock(leafClasses, true)}
                        } else in.decodeError(${"expected key: \"" + discrFieldName + '"'})
                      } else {
                        in.resetMark()
                        in.readNullOrTokenError(default, '{')
                      }"""
                } else {
                  q"""in.setMark()
                      if (in.isNextToken('{')) {
                        if (in.skipToKey($discrFieldName)) {
                          val l = in.readStringAsCharBuf()
                          ..${genReadSubclassesBlock(leafClasses, true)}
                        } else in.requiredFieldError($discrFieldName)
                      } else {
                        in.resetMark()
                        in.readNullOrTokenError(default, '{')
                      }"""
                }
            }
          } else if (isNonAbstractScalaClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
            // Skip discriminators that are serialized for ADT leaf classes when `alwaysEmitDiscriminator` is turned on
            val discr =
              if (discriminator.isEmpty && cfg.alwaysEmitDiscriminator && hasSealedParent(tpe)) skipDiscriminatorField
              else discriminator
            withDecoderFor(new DecoderMethodKey(tpe, false, discr), default) {
              genReadNonAbstractScalaClass(types, discr)
            }
          } else if (isConstType(tpe)) genReadConstType(tpe, isStringified)
          else cannotFindValueCodecError(tpe)
        }
      }

      def genWriteNonAbstractScalaClass(types: List[Type], discriminator: Tree): Tree = {
        val tpe = types.head
        val classInfo = getClassInfo(tpe)
        if (cfg.encodingOnly && discriminator.nonEmpty) { // otherwise collisions are checked by decoders
          cfg.discriminatorFieldName.foreach(n => checkFieldNameCollisions(tpe, classInfo.fields.map(_.mappedName) :+ n))
        }
        // Default values of transient fields are used as arguments for dependent default values to be consistent with decoding
        val defaultValues =
          if (cfg.transientDefault && classInfo.paramLists.exists(_.exists(_.defaultValue.isDefined))) {
            genDefaultValues(classInfo.paramLists, genParamValues(classInfo.paramLists, tpe, null, (fieldInfo, _) => q"x.${fieldInfo.getter}"))
          } else null
        var i = -1
        val writeFields = classInfo.fields.map { fieldInfo =>
          i += 1
          val fTpe = fieldInfo.resolvedTpe
          val allTypes = fTpe :: types
          (if (defaultValues eq null) None
          else defaultValues(i)) match {
            case Some(d) =>
              if (cfg.transientEmpty && fTpe <:< typeOf[Iterable[?]]) {
                q"""val v = x.${fieldInfo.getter}
                    if (!v.isEmpty && v != $d) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else if (cfg.transientEmpty && fTpe <:< typeOf[Iterator[?]]) {
                q"""val v = x.${fieldInfo.getter}
                    if (v.hasNext && v != $d) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else if (cfg.transientNone && isOption(fTpe, types)) {
                q"""val v = x.${fieldInfo.getter}
                    if ((v ne _root_.scala.None) && v != $d) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v.get", typeArg1(fTpe) :: allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else if (fTpe <:< typeOf[Array[?]]) {
                val methodKey = new EqualsMethodKey(fTpe)
                val cond =
                  if (cfg.transientEmpty) {
                    q"v.length != 0 && !${withEqualsFor(methodKey, q"v", d)(genArrayEquals(fTpe))}"
                  } else q"!${withEqualsFor(methodKey, q"v", d)(genArrayEquals(fTpe))}"
                q"""val v = x.${fieldInfo.getter}
                    if ($cond) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else {
                q"""val v = x.${fieldInfo.getter}
                    if (v != $d) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              }
            case None =>
              if (cfg.transientEmpty && fTpe <:< typeOf[Iterable[?]]) {
                q"""val v = x.${fieldInfo.getter}
                    if (!v.isEmpty) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else if (cfg.transientEmpty && fTpe <:< typeOf[Iterator[?]]) {
                q"""val v = x.${fieldInfo.getter}
                    if (v.hasNext) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else if (cfg.transientNone && isOption(fTpe, types)) {
                q"""val v = x.${fieldInfo.getter}
                    if (v ne _root_.scala.None) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v.get", typeArg1(fTpe) :: allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else if (cfg.transientEmpty && fTpe <:< typeOf[Array[?]]) {
                q"""val v = x.${fieldInfo.getter}
                    if (v.length != 0) {
                      ..${genWriteConstantKey(fieldInfo.mappedName)}
                      ..${genWriteVal(q"v", allTypes, fieldInfo.isStringified, EmptyTree)}
                    }"""
              } else {
                q"""..${genWriteConstantKey(fieldInfo.mappedName)}
                    ..${genWriteVal(q"x.${fieldInfo.getter}", allTypes, fieldInfo.isStringified, EmptyTree)}"""
              }
          }
        }
        val allWriteFields =
          if (discriminator.isEmpty) writeFields
          else discriminator +: writeFields
        q"""out.writeObjectStart()
            ..$allWriteFields
            out.writeObjectEnd()"""
      }

      def getWriteConstType(tpe: c.universe.Type, m: c.universe.Tree, isStringified: Boolean): Tree = tpe match {
        case ConstantType(Constant(s: String)) => genWriteConstantVal(s)
        case ConstantType(Constant(_: Char)) => q"out.writeVal($m)"
        case ConstantType(Constant(_: Boolean)) | ConstantType(Constant(_: Byte)) | ConstantType(Constant(_: Short)) |
          ConstantType(Constant(_: Int)) | ConstantType(Constant(_: Long)) | ConstantType(Constant(_: Float)) |
          ConstantType(Constant(_: Double)) =>
          if (isStringified) q"out.writeValAsString($m)"
          else q"out.writeVal($m)"
        case _ => cannotFindValueCodecError(tpe)
      }

      def genWriteVal(m: Tree, types: List[Type], isStringified: Boolean, discriminator: Tree,
                      isAdtLeaf: Boolean = false): Tree = {
        val tpe = types.head
        val implValueCodec = findImplicitValueCodec(tpe, isAdtLeaf)
        if (implValueCodec.nonEmpty) q"$implValueCodec.encodeValue($m, out)"
        else if (tpe =:= typeOf[String]) q"out.writeVal($m)"
        else if (tpe =:= definitions.BooleanTpe || tpe =:= typeOf[java.lang.Boolean] || tpe =:= definitions.ByteTpe ||
          tpe =:= typeOf[java.lang.Byte] || tpe =:= definitions.ShortTpe || tpe =:= typeOf[java.lang.Short] ||
          tpe =:= definitions.IntTpe || tpe =:= typeOf[java.lang.Integer] || tpe =:= definitions.LongTpe ||
          tpe =:= typeOf[java.lang.Long] || tpe =:= definitions.FloatTpe || tpe =:= typeOf[java.lang.Float] ||
          tpe =:= definitions.DoubleTpe || tpe =:= typeOf[java.lang.Double] || tpe =:= typeOf[BigInt] ||
          tpe =:= typeOf[BigDecimal]) {
          if (isStringified) q"out.writeValAsString($m)"
          else q"out.writeVal($m)"
        } else if (tpe =:= definitions.CharTpe || tpe =:= typeOf[java.lang.Character] ||
          tpe =:= typeOf[java.util.UUID] || tpe =:= typeOf[Duration] || tpe =:= typeOf[Instant] ||
          tpe =:= typeOf[LocalDate] || tpe =:= typeOf[LocalDateTime] || tpe =:= typeOf[LocalTime] ||
          tpe =:= typeOf[MonthDay] || tpe =:= typeOf[OffsetDateTime] || tpe =:= typeOf[OffsetTime] ||
          tpe =:= typeOf[Period] || tpe =:= typeOf[Year] || tpe =:= typeOf[YearMonth] ||
          tpe =:= typeOf[ZonedDateTime] || tpe =:= typeOf[ZoneId] || tpe =:= typeOf[ZoneOffset]) q"out.writeVal($m)"
        else if ({
          checkRecursionInTypes(types)
          isOption(tpe, types.tail)
        }) withOptionalEncoderFor(types, isStringified, m) { m =>
          q"""if ($m ne _root_.scala.None) ${genWriteVal(q"$m.get", typeArg1(tpe) :: types, isStringified, EmptyTree)}
              else out.writeNull()"""
        } else if (isValueClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) {
          genWriteVal(q"$m.${valueClassValueSymbol(tpe)}", valueClassValueType(tpe) :: types, isStringified, EmptyTree)
        } else {
          val isColl = isCollection(tpe)
          val methodKey = new EncoderMethodKey(tpe, isStringified && isStringifiable(tpe), discriminator)
          if (isColl) {
            if (tpe <:< typeOf[Array[?]] || isImmutableArraySeq(tpe) || isMutableArraySeq(tpe)) withEncoderFor(methodKey, m) {
              val tpe1 = typeArg1(tpe)
              val types1 = tpe1 :: types

              // Array sequences can be backed by arrays of other types than `Array[$tpe1]` (e.g. `Array[AnyRef]` for
              // ones created by `untagged` factories or by `map` calls), so the underlying array is iterated directly
              // only when it has the expected type, otherwise elements are accessed by indexes of the sequence
              def genWriteArraySeq(array: Tree): Tree = {
                val arrayTpt = tq"_root_.scala.Array[$tpe1] @_root_.scala.unchecked"
                val writeUnderlyingArray = CaseDef(Bind(TermName("xs"), Typed(Ident(c.universe.termNames.WILDCARD), arrayTpt)),
                  EmptyTree,
                  q"""val l = xs.length
                      var i = 0
                      while (i < l) {
                        ..${genWriteVal(q"xs(i)", types1, isStringified, EmptyTree)}
                        i += 1
                      }""")
                val writeByIndexes =
                  cq"""_ =>
                        val l = x.length
                        var i = 0
                        while (i < l) {
                          ..${genWriteVal(q"x(i)", types1, isStringified, EmptyTree)}
                          i += 1
                        }"""
                q"""out.writeArrayStart()
                    ($array: _root_.scala.Any) match {
                      case ..${List(writeUnderlyingArray, writeByIndexes)}
                    }
                    out.writeArrayEnd()"""
              }

              if (isImmutableArraySeq(tpe)) genWriteArraySeq(q"x.unsafeArray")
              else if (isMutableArraySeq(tpe)) genWriteArraySeq(q"x.array")
              else {
                q"""out.writeArrayStart()
                    val l = x.length
                    var i = 0
                    while (i < l) {
                      ..${genWriteVal(q"x(i)", types1, isStringified, EmptyTree)}
                      i += 1
                    }
                    out.writeArrayEnd()"""
              }
            } else if (tpe <:< typeOf[immutable.IntMap[?]] || tpe <:< typeOf[mutable.LongMap[?]] ||
                tpe <:< typeOf[immutable.LongMap[?]]) withEncoderFor(methodKey, m) {
              val types1 = typeArg1(tpe) :: types
              if (isScala213) {
                val writeVal2 = genWriteVal(q"v", types1, isStringified, EmptyTree)
                if (cfg.mapAsArray) {
                  val writeVal1 =
                    if (isStringified) q"out.writeValAsString(k)"
                    else q"out.writeVal(k)"
                  genWriteMapAsArrayScala213(q"x", writeVal1, writeVal2)
                } else genWriteMapScala213(q"x", q"out.writeKey(k)", writeVal2)
              } else {
                val writeVal2 = genWriteVal(q"kv._2", types1, isStringified, EmptyTree)
                if (cfg.mapAsArray) {
                  val writeVal1 =
                    if (isStringified) q"out.writeValAsString(kv._1)"
                    else q"out.writeVal(kv._1)"
                  genWriteMapAsArray(q"x", writeVal1, writeVal2)
                } else genWriteMap(q"x", q"out.writeKey(kv._1)", writeVal2)
              }
            } else if (tpe <:< typeOf[collection.Map[?, ?]] || isCollisionProofHashMap(tpe)) withEncoderFor(methodKey, m) {
              val tpe1 = typeArg1(tpe)
              val tpe2 = typeArg2(tpe)
              val types1 = tpe1 :: types
              val types2 = tpe2 :: types
              if (isScala213) {
                val writeVal2 = genWriteVal(q"v", types2, isStringified, EmptyTree)
                if (cfg.mapAsArray) {
                  genWriteMapAsArrayScala213(q"x", genWriteVal(q"k", types1, isStringified, EmptyTree), writeVal2)
                } else genWriteMapScala213(q"x", genWriteKey(q"k", types1), writeVal2)
              } else {
                val writeVal2 = genWriteVal(q"kv._2", types2, isStringified, EmptyTree)
                if (cfg.mapAsArray) {
                  genWriteMapAsArray(q"x", genWriteVal(q"kv._1", types1, isStringified, EmptyTree), writeVal2)
                } else genWriteMap(q"x", genWriteKey(q"kv._1", types1), writeVal2)
              }
            } else if (tpe <:< typeOf[BitSet]) withEncoderFor(methodKey, m) {
              genWriteArray(q"x",
                if (isStringified) q"out.writeValAsString(x)"
                else q"out.writeVal(x)")
            } else if (tpe <:< typeOf[List[?]]) withEncoderFor(methodKey, m) {
              val tpe1 = typeArg1(tpe)
              q"""out.writeArrayStart()
                  val n = _root_.scala.Nil
                  var l: _root_.scala.collection.immutable.List[$tpe1] = x
                  while (l ne n) {
                    ..${genWriteVal(q"l.head", tpe1 :: types, isStringified, EmptyTree)}
                    l = l.tail
                  }
                  out.writeArrayEnd()"""
            } else if (tpe <:< typeOf[IndexedSeq[?]]) withEncoderFor(methodKey, m) {
              val types1 = typeArg1(tpe) :: types
              q"""out.writeArrayStart()
                  val l = x.length
                  if (l <= 32) {
                    var i = 0
                    while (i < l) {
                      ..${genWriteVal(q"x(i)", types1, isStringified, EmptyTree)}
                      i += 1
                    }
                  } else {
                    x.foreach { x =>
                      ..${genWriteVal(q"x", types1, isStringified, EmptyTree)}
                    }
                  }
                  out.writeArrayEnd()"""
            } else if (tpe <:< typeOf[Iterable[?]]) withEncoderFor(methodKey, m) {
              genWriteArray(q"x", genWriteVal(q"x", typeArg1(tpe) :: types, isStringified, EmptyTree))
            } else if (tpe <:< typeOf[Iterator[?]]) withEncoderFor(methodKey, m) {
              genWriteArray2(q"x", genWriteVal(q"v", typeArg1(tpe) :: types, isStringified, EmptyTree))
            } else cannotFindValueCodecError(tpe)
          } else if (tpe <:< typeOf[Enumeration#Value] &&
              checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m) {
            if (cfg.useScalaEnumValueId) {
              if (isStringified) q"out.writeValAsString(x.id)"
              else q"out.writeVal(x.id)"
            } else genWriteScala2EnumerationName(tpe, q"x", genWriteConstantVal(_), s => q"out.writeVal($s)")
          } else if (isJavaEnum(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m) {
            val enumInfo = getJavaEnumInfo(tpe)
            genWriteJavaEnumName(tpe, q"x", genWriteConstantVal(_), {
              if (enumInfo.hasTransformed) q"""out.encodeError("illegal enum value: " + x)"""
              else if (enumInfo.doEncoding) q"out.writeVal(x.name)"
              else q"out.writeNonEscapedAsciiVal(x.name)"
            })
          } else if (isTuple(tpe)) withEncoderFor(methodKey, m) {
            val writeFields = typeArgs(tpe).map {
              var i = 0
              fTpe =>
                i += 1
                genWriteVal(q"x.${TermName(s"_$i")}", fTpe :: types, isStringified, EmptyTree)
            }
            q"""out.writeArrayStart()
                ..$writeFields
                out.writeArrayEnd()"""
          } else if (tpe.typeSymbol.isModuleClass && !(cfg.alwaysEmitDiscriminator && hasSealedParent(tpe)) &&
              checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m) {
            q"""out.writeObjectStart()
                ..$discriminator
                out.writeObjectEnd()"""
          } else if ((isSealedClass(tpe) || (cfg.alwaysEmitDiscriminator && hasSealedParent(tpe))) &&
              checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m) {
            def genWriteLeafClass(subTpe: Type, discriminator: Tree): Tree =
              if (subTpe != tpe) genWriteVal(q"x", subTpe :: types, isStringified, discriminator, isAdtLeaf = true)
              else genWriteNonAbstractScalaClass(types, discriminator)

            val leafClasses = adtLeafClasses(tpe)
            val writeSubclasses = cfg.discriminatorFieldName.fold {
              leafClasses.map { subTpe =>
                if (!cfg.circeLikeObjectEncoding && subTpe.typeSymbol.isModuleClass) {
                  cq"x: $subTpe => ${genWriteConstantVal(discriminatorValue(subTpe))}"
                } else {
                  cq"""x: $subTpe =>
                       out.writeObjectStart()
                       ${genWriteConstantKey(discriminatorValue(subTpe))}
                       ${genWriteLeafClass(subTpe, EmptyTree)}
                       out.writeObjectEnd()"""
                }
              }
            } { discrFieldName =>
                leafClasses.map { subTpe =>
                  val writeDiscriminatorField =
                    q"""..${genWriteConstantKey(discrFieldName)}
                        ..${genWriteConstantVal(discriminatorValue(subTpe))}"""
                  cq"x: $subTpe => ${genWriteLeafClass(subTpe, writeDiscriminatorField)}"
                }
            }
            q"""x match {
                  case ..$writeSubclasses
                }"""
          } else if (isNonAbstractScalaClass(tpe) && checkNestedClassDerivation(types, isAdtLeaf)) withEncoderFor(methodKey, m) {
            genWriteNonAbstractScalaClass(types, discriminator)
          } else if (isConstType(tpe)) getWriteConstType(tpe, m, isStringified)
          else cannotFindValueCodecError(tpe)
        }
      }

      def isUsed(name: Name, body: Tree): Boolean = body.exists {
        case Ident(n) => n == name
        case _ => false
      }

      // Removes unused parameters of decoding and encoding methods with arguments of their calls, and names of other unused
      // parameters and variables to avoid 'parameter ... is never used' warnings. It is repeated while new unused parameters
      // are found, because their removal can turn parameters of callers to unused ones
      @tailrec
      def removeUnusedParams(tree: Tree): Tree = {
        val size = unusedParamIndices.size
        val transformed = new Transformer {
          private[this] def without[A](xs: List[A], i: Int): List[A] = xs.take(i) ++ xs.drop(i + 1)

          override def transform(tree: Tree): Tree = super.transform(tree) match {
            case Apply(fun @ Ident(name: TermName), args) if args.size == 2 && unusedParamIndices.contains(name) &&
              fun.symbol == NoSymbol => // calls of methods with the same name in found implicit codecs are already typed
              treeCopy.Apply(tree, fun, without(args, unusedParamIndices(name)))
            case DefDef(mods, name, tparams, List(params), tpt, rhs) if params.size == 2 && paramIndices.contains(name) &&
              !isUsed(params(paramIndices(name)).name, rhs) =>
              unusedParamIndices.update(name, paramIndices(name))
              treeCopy.DefDef(tree, mods, name, tparams, without(params, paramIndices(name)) :: Nil, tpt, rhs)
            case Function(params, body) if params.exists(p => p.tpt.isEmpty && !isUsed(p.name, body)) =>
              treeCopy.Function(tree, params.map { p =>
                if (!p.tpt.isEmpty || isUsed(p.name, body)) p
                else ValDef(Modifiers(Flag.PARAM | Flag.SYNTHETIC), TermName(c.freshName("x$")), p.tpt, p.rhs)
              }, body)
            case CaseDef(Bind(name: TermName, pat: Typed), guard, body) if !isUsed(name, guard) && !isUsed(name, body) =>
              treeCopy.CaseDef(tree, pat, guard, body)
            case Block(ValDef(_, name, _, rhs @ Apply(Select(_, TermName("next")), Nil)) :: stats, expr)
              if !(expr :: stats).exists(isUsed(name, _)) => treeCopy.Block(tree, rhs :: stats, expr) // see `genWriteArray2`
            case transformed => transformed
          }
        }.transform(tree)
        if (unusedParamIndices.size == size) transformed
        else removeUnusedParams(transformed)
      }

      val types = rootTpe :: Nil
      val codec = removeUnusedParams(
        q"""{
              @_root_.java.lang.SuppressWarnings(_root_.scala.Array("org.wartremover.warts.All"))
              val x = new _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonValueCodec[$rootTpe] {
                @_root_.scala.inline
                def nullValue: $rootTpe = ${
                  if (cfg.encodingOnly) q"_root_.scala.Predef.???"
                  else genNullValue(types)
                }

                @_root_.scala.inline
                def decodeValue(in: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonReader, default: $rootTpe): $rootTpe = ${
                  if (cfg.encodingOnly) q"_root_.scala.Predef.???"
                  else genReadVal(types, q"default", cfg.isStringified, EmptyTree)
                }

                @_root_.scala.inline
                def encodeValue(x: $rootTpe, out: _root_.com.github.plokhotnyuk.jsoniter_scala.core.JsonWriter): _root_.scala.Unit = ${
                  if (cfg.decodingOnly) q"_root_.scala.Predef.???"
                  else genWriteVal(q"x", types, cfg.isStringified, EmptyTree)
                }

                ..$trees
              }
              x
            }""")
      if (c.settings.contains("print-codecs") ||
        c.inferImplicitValue(c.typecheck(tq"com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig.PrintCodec", c.TYPEmode).tpe) != EmptyTree) {
        c.info(c.enclosingPosition, s"Generated JSON codec for type '$rootTpe':\n${showCode(codec)}", force = true)
      }
      c.Expr[JsonValueCodec[A]](codec)
    }
  }

  private[this] def isEncodingRequired(s: String): Boolean = {
    val len = s.length
    var i = 0
    while (i < len && JsonWriter.isNonEscapedAscii(s.charAt(i))) i += 1
    i != len
  }

  private[this] def groupByOrdered[A, K](xs: collection.Seq[A])(f: A => K): collection.Seq[(K, collection.Seq[A])] =
    xs.foldLeft(new mutable.LinkedHashMap[K, ArrayBuffer[A]]) { (m, x) =>
      m.getOrElseUpdate(f(x), new ArrayBuffer[A]) += x
      m
    }.toSeq

  private[this] def duplicated[A](xs: collection.Seq[A]): collection.Seq[A] = xs.filter {
    val seen = new mutable.HashSet[A]
    x => !seen.add(x)
  }
}
