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

package com.github.plokhotnyuk.jsoniter_scala.docs

import com.github.plokhotnyuk.jsoniter_scala.docs.Highlighter.escape
import java.util.regex.Matcher

/**
  * Options of a library that are shown in the comparison. Empty texts mean that no option was found in its API. Names
  * are written like `{package.Class#member}` or `{package.Class=shown text}`, and are checked by
  * [[ComparedOptions.html]]. Tests in `ComparedOptionsSpec` check that they work.
  */
final case class ComparedOptions(
  codecs: String, // where codecs are configured
  names: String = "", // of all fields
  name: String = "", // of one field
  discriminator: String = "",
  defaults: String = "", // turns on default values for missing fields
  missing: String = "", // makes missing fields errors
  nulls: String = "", // makes `null` values of strings errors
  unknown: String = "", // makes unknown fields errors
  duplicated: String = "", // makes duplicated fields errors
  output: String = "", // of default and empty values
  digits: String = "", // limits for big numbers
  collections: String = "", // limits for the size
  indentation: String = "",
  ascii: String = "", // escaping of other characters
  tail: String = "", // text after JSON
  depth: String = "",
  strings: String = "", // limits for the length
  buffers: String = "",
  errors: String = "")

object ComparedOptions {
  private val core = "com.github.plokhotnyuk.jsoniter_scala.core"
  private val maker = "com.github.plokhotnyuk.jsoniter_scala.macros.CodecMakerConfig"
  private val byConfigs = ComparedOptions("",
    indentation = s"{$core.WriterConfig#withIndentionStep}",
    ascii = s"{$core.WriterConfig#withEscapeUnicode}",
    tail = s"{$core.ReaderConfig#withCheckForEndOfInput}",
    strings = s"{$core.ReaderConfig#withMaxCharBufSize}",
    buffers = s"{$core.ReaderConfig#withPreferredBufSize}, {$core.ReaderConfig#withMaxBufSize}, and " +
      s"{$core.WriterConfig#withPreferredBufSize}",
    errors = s"{$core.ReaderConfig#withAppendHexDumpToParseException}, {$core.ReaderConfig#withHexDumpSize}, and " +
      s"{$core.ReaderConfig#withThrowReaderExceptionWithStackTrace}")

  val jsoniterScala: ComparedOptions = byConfigs.copy(
    codecs = "At compile time, by options of <code>make</code> and annotations. Wrong combinations don't compile",
    names = s"{$maker#withFieldNameMapper=withFieldNameMapper}",
    name = "{@com.github.plokhotnyuk.jsoniter_scala.macros.named}",
    discriminator = s"{$maker#withDiscriminatorFieldName=withDiscriminatorFieldName} and " +
      s"{$maker#withAdtLeafClassNameMapper=withAdtLeafClassNameMapper}",
    unknown = s"{$maker#withSkipUnexpectedFields=withSkipUnexpectedFields}",
    duplicated = s"{$maker#withCheckFieldDuplication=withCheckFieldDuplication}",
    output = s"{$maker#withTransientDefault=withTransientDefault}, {$maker#withTransientEmpty=withTransientEmpty}, " +
      s"and {$maker#withTransientNone=withTransientNone}",
    digits = s"{$maker#withBigIntDigitsLimit=withBigIntDigitsLimit}, " +
      s"{$maker#withBigDecimalDigitsLimit=withBigDecimalDigitsLimit}, and more",
    collections = s"{$maker#withMapMaxInsertNumber=withMapMaxInsertNumber}, " +
      s"{$maker#withSetMaxInsertNumber=withSetMaxInsertNumber}, and {$maker#withBitSetValueLimit=withBitSetValueLimit}, " +
      "1024 by default. No limit for others",
    depth = "No limit for unknown fields. Recursive types need " +
      s"{$maker#withAllowRecursiveTypes=withAllowRecursiveTypes}, and too deep values of them overflow the stack")

  val borer: ComparedOptions = ComparedOptions(
    codecs = "By implicit values and annotations",
    name = "{@io.bullet.borer.derivation.key}",
    discriminator = "{io.bullet.borer.AdtEncodingStrategy#flat}",
    output = "{io.bullet.borer.derivation.DerivationConfig#encodeCaseClassMemberDefaultValues}",
    digits = "{io.bullet.borer.Json$DecodingConfig#maxNumberMantissaDigits}",
    indentation = "{io.bullet.borer.EncodingSetup$JsonApi#withPrettyRendering=withPrettyRendering}",
    tail = "{io.bullet.borer.DecodingSetup$Api#withPrefixOnly=withPrefixOnly}",
    strings = "{io.bullet.borer.Json$DecodingConfig#maxStringLength}, which isn't checked for strings that fit in " +
      "the buffer",
    buffers = "{io.bullet.borer.Json$DecodingConfig#initialCharbufferSize} and " +
      "{io.bullet.borer.Json$EncodingConfig#bufferSize}")

  private val circeConfiguration = "io.circe.derivation.Configuration"
  val circe: ComparedOptions = ComparedOptions(
    codecs = "At runtime, by an implicit <code>Configuration</code>",
    names = s"{$circeConfiguration#withTransformMemberNames}",
    name = "{io.circe.Codec#forProduct2}, and others with names of all fields",
    discriminator = s"{$circeConfiguration#withDiscriminator}",
    defaults = s"{$circeConfiguration#withDefaults}",
    unknown = s"{$circeConfiguration#withStrictDecoding}",
    duplicated = "{io.circe.jawn.JawnParser=JawnParser(allowDuplicateKeys = false)}",
    output = "{io.circe.Printer#dropNullValues} for <code>null</code> only",
    digits = "{io.circe.jawn.JawnParser=JawnParser(maxValueSize)}",
    indentation = "{io.circe.Printer#indented}",
    ascii = "{io.circe.Printer#escapeNonAscii}",
    strings = "{io.circe.jawn.JawnParser=JawnParser(maxValueSize)}",
    buffers = "{io.circe.Printer#predictSize}")

  private val circeCodec = "com.github.plokhotnyuk.jsoniter_scala.circe.JsoniterScalaCodec$#jsonCodec"
  val circeJsoniter: ComparedOptions = byConfigs.copy(
    codecs = circe.codecs,
    names = circe.names,
    name = circe.name,
    discriminator = circe.discriminator,
    defaults = circe.defaults,
    unknown = circe.unknown,
    output = s"<code>doSerialize</code> of {$circeCodec=jsonCodec}",
    digits = s"<code>numberParser</code> of {$circeCodec=jsonCodec}",
    depth = s"<code>maxDepth</code> of {$circeCodec=jsonCodec}")

  private val fory = "org.apache.fory.json.ForyJsonBuilder"
  val foryJson: ComparedOptions = ComparedOptions(
    codecs = "At runtime, by <code>ForyJsonBuilder</code> and annotations",
    names = s"{$fory#withPropertyNamingStrategy=withPropertyNamingStrategy}",
    name = "{@org.apache.fory.json.annotation.JsonProperty}",
    discriminator = "{@org.apache.fory.json.annotation.JsonSubTypes}",
    missing = s"{$fory#failOnMissingRequiredProperties=failOnMissingRequiredProperties}",
    nulls = s"{$fory#onNullRead=onNullRead(FAIL)}, also for options",
    duplicated = s"{$fory#failOnDuplicateProperties=failOnDuplicateProperties}",
    output = s"{$fory#defaultPropertyInclusion=defaultPropertyInclusion} for empty values, and " +
      "{@org.apache.fory.json.annotation.JsonInclude} for default ones",
    collections = s"{$fory#withMaxGraphMemoryBytes=withMaxGraphMemoryBytes} for all parsed objects, 128 MB by default",
    indentation = "{org.apache.fory.json.ForyJson#toPrettyJson=toPrettyJson}",
    ascii = s"{$fory#escapeNonAscii=escapeNonAscii}",
    depth = s"{$fory#maxDepth=maxDepth}, 20 by default",
    buffers = s"{$fory#withBufferSizeLimitBytes=withBufferSizeLimitBytes}")

  private val constraints = "tools.jackson.core.StreamReadConstraints$Builder"
  val jackson: ComparedOptions = ComparedOptions(
    codecs = "At runtime, by <code>JsonMapper.builder()</code> and annotations",
    names = "{tools.jackson.databind.PropertyNamingStrategies}",
    name = "{@com.fasterxml.jackson.annotation.JsonProperty}",
    discriminator = "{@com.fasterxml.jackson.annotation.JsonTypeInfo}, with " +
      "{@com.fasterxml.jackson.annotation.JsonSubTypes} for reading by short names",
    missing = "{tools.jackson.databind.DeserializationFeature#FAIL_ON_MISSING_CREATOR_PROPERTIES=" +
      "FAIL_ON_MISSING_CREATOR_PROPERTIES}, also for fields with default values",
    nulls = "{tools.jackson.databind.DeserializationFeature#FAIL_ON_NULL_CREATOR_PROPERTIES=" +
      "FAIL_ON_NULL_CREATOR_PROPERTIES}",
    unknown = "{tools.jackson.databind.DeserializationFeature#FAIL_ON_UNKNOWN_PROPERTIES=FAIL_ON_UNKNOWN_PROPERTIES}",
    duplicated = "{tools.jackson.core.StreamReadFeature#STRICT_DUPLICATE_DETECTION=STRICT_DUPLICATE_DETECTION}",
    output = "{@com.fasterxml.jackson.annotation.JsonInclude} for empty values only",
    digits = s"{$constraints#maxNumberLength=StreamReadConstraints.maxNumberLength}",
    collections = s"{$constraints#maxTokenCount=StreamReadConstraints.maxTokenCount} for the whole message, no limit by " +
      "default",
    indentation = "{tools.jackson.databind.SerializationFeature#INDENT_OUTPUT=INDENT_OUTPUT}",
    ascii = "{tools.jackson.core.json.JsonWriteFeature#ESCAPE_NON_ASCII=ESCAPE_NON_ASCII}",
    tail = "{tools.jackson.databind.DeserializationFeature#FAIL_ON_TRAILING_TOKENS=FAIL_ON_TRAILING_TOKENS}",
    depth = s"{$constraints#maxNestingDepth=StreamReadConstraints.maxNestingDepth}, 500 by default",
    strings = s"{$constraints#maxStringLength=StreamReadConstraints.maxStringLength}, 100000000 by default",
    errors = "{tools.jackson.core.StreamReadFeature#INCLUDE_SOURCE_IN_LOCATION=INCLUDE_SOURCE_IN_LOCATION}")

  private val json4s = ComparedOptions(
    codecs = "At runtime, by an implicit <code>Formats</code>",
    names = "{org.json4s.MonadicJValue#snakizeKeys=snakizeKeys}, " +
      "{org.json4s.MonadicJValue#camelizeKeys=camelizeKeys}, and others for trees",
    name = "{org.json4s.FieldSerializer#renameFrom} and {org.json4s.FieldSerializer#renameTo}",
    discriminator = "{org.json4s.ShortTypeHints} or {org.json4s.FullTypeHints}",
    nulls = "{org.json4s.Formats#disallowNull}",
    unknown = "{org.json4s.Formats#withStrictFieldDeserialization} with {org.json4s.FieldSerializer} for the class",
    output = "{org.json4s.Formats#withEmptyValueStrategy}")
  private val json4sMapper = "Options of Jackson, by {org.json4s.jackson.JsonMethods#mapper=mapper}"
  val json4sJackson: ComparedOptions = json4s.copy(
    digits = json4sMapper,
    collections = json4sMapper,
    indentation = "{org.json4s.jackson.JsonMethods#pretty=pretty}",
    ascii = json4sMapper,
    tail = "{com.fasterxml.jackson.databind.DeserializationFeature#FAIL_ON_TRAILING_TOKENS=FAIL_ON_TRAILING_TOKENS} " +
      "of Jackson, by {org.json4s.jackson.JsonMethods#mapper=mapper}",
    depth = json4sMapper,
    strings = json4sMapper,
    errors = json4sMapper)
  val json4sNative: ComparedOptions = json4s.copy(
    indentation = "{org.json4s.native.JsonMethods#pretty=pretty}",
    ascii = "{org.json4s.Formats#withEscapeUnicode}")

  private val playConfiguration = "play.api.libs.json.JsonConfiguration"
  val playJson: ComparedOptions = ComparedOptions(
    codecs = "By an implicit <code>JsonConfiguration</code>, and by macro options at compile time",
    names = s"{$playConfiguration#naming}",
    name = "{play.api.libs.json.JsPath} with names of all fields",
    discriminator = s"{$playConfiguration#discriminator} and {$playConfiguration#typeNaming}",
    output = "{play.api.libs.json.OptionHandlers} for <code>None</code>",
    digits = "System properties, like {play.api.libs.json.JsonConfig#digitsLimitProperty}",
    indentation = "{play.api.libs.json.Json#prettyPrint}",
    ascii = "{play.api.libs.json.Json#asciiStringify}")
  val playJsonJsoniter: ComparedOptions = byConfigs.copy(
    codecs = playJson.codecs,
    names = playJson.names,
    name = playJson.name,
    discriminator = playJson.discriminator,
    output = playJson.output)

  val smithy4s: ComparedOptions = byConfigs.copy(
    codecs = "By traits in Smithy models",
    name = "{smithy.api.JsonName=@jsonName}",
    discriminator = "{alloy.Discriminated=@discriminated} and {alloy.Untagged=@untagged}",
    output = "{smithy4s.json.JsoniterCodecCompiler#withFieldFilter}",
    collections = "{smithy4s.json.JsoniterCodecCompiler#withMaxArity}, 1024 by default")

  val sprayJson: ComparedOptions = ComparedOptions(
    codecs = "At runtime, by arguments of <code>jsonFormat</code>",
    names = "{spray.json.ProductFormats#extractFieldNames=extractFieldNames}, which can be overridden",
    name = "{spray.json.ProductFormats#jsonFormat=jsonFormat} with names of all fields",
    output = "{spray.json.NullOptions} for <code>None</code>",
    digits = "{spray.json.JsonParserSettings#withMaxNumberCharacters}",
    indentation = "{spray.json.JsValue#prettyPrint=prettyPrint}",
    depth = "{spray.json.JsonParserSettings#withMaxDepth}, 1000 by default")

  private val upickle = "upickle.AttributeTagged"
  val uPickle: ComparedOptions = ComparedOptions(
    codecs = "In your own object instead of <code>upickle.default</code>, and by annotations",
    names = s"{$upickle#objectAttributeKeyReadMap=objectAttributeKeyReadMap} and " +
      s"{$upickle#objectAttributeKeyWriteMap=objectAttributeKeyWriteMap}",
    name = "{@upickle.implicits.key}",
    discriminator = s"{$upickle#tagName=tagName}",
    unknown = s"{$upickle#allowUnknownKeys=allowUnknownKeys}",
    output = s"{$upickle#serializeDefaults=serializeDefaults}",
    indentation = s"<code>indent</code> of {$upickle#write=write}",
    ascii = s"<code>escapeUnicode</code> of {$upickle#write=write}",
    errors = s"<code>trace</code> of {$upickle#read=read} for the path, which is added by default")

  private val weepickle = "com.rallyhealth.weepickle.v1.implicits"
  private val weepickleParser = "Options of Jackson, by own {com.rallyhealth.weejson.v1.jackson.JsonParserOps}"
  val weePickle: ComparedOptions = ComparedOptions(
    codecs = "At compile time, by annotations",
    name = s"{@$weepickle.key}",
    discriminator = s"{@$weepickle.discriminator}",
    duplicated = "{com.fasterxml.jackson.core.StreamReadFeature#STRICT_DUPLICATE_DETECTION=" +
      "STRICT_DUPLICATE_DETECTION} of Jackson, by own {com.rallyhealth.weejson.v1.jackson.JsonParserOps}",
    output = s"{@$weepickle.dropDefault}",
    digits = weepickleParser,
    collections = weepickleParser,
    indentation = "{com.rallyhealth.weejson.v1.jackson.ToPrettyJson$}",
    ascii = "Options of Jackson, by own {com.rallyhealth.weejson.v1.jackson.JsonGeneratorOps}",
    depth = weepickleParser,
    strings = weepickleParser,
    errors = weepickleParser)

  private val deriver = "zio.blocks.schema.json.JsonCodecDeriver"
  private val zioBlocksConfigs = "zio.blocks.schema.json"
  val zioBlocks: ComparedOptions = ComparedOptions(
    codecs = "At runtime, by <code>JsonCodecDeriver</code> and annotations",
    names = s"{$deriver#withFieldNameMapper=withFieldNameMapper}",
    name = "{@zio.blocks.schema.Modifier$rename=@Modifier.rename}",
    discriminator = s"{$deriver#withDiscriminatorKind=withDiscriminatorKind}",
    unknown = s"{$deriver#withRejectExtraFields=withRejectExtraFields}",
    output = s"{$deriver#withTransientDefaultValue=withTransientDefaultValue}, " +
      s"{$deriver#withTransientEmptyCollection=withTransientEmptyCollection}, and " +
      s"{$deriver#withTransientNone=withTransientNone}",
    indentation = s"{$zioBlocksConfigs.WriterConfig#withIndentionStep}",
    ascii = s"{$zioBlocksConfigs.WriterConfig#withEscapeUnicode}",
    tail = s"{$zioBlocksConfigs.ReaderConfig#withCheckForEndOfInput}",
    strings = s"{$zioBlocksConfigs.ReaderConfig#withMaxCharBufSize}",
    buffers = s"{$zioBlocksConfigs.ReaderConfig#withPreferredBufSize}, " +
      s"{$zioBlocksConfigs.ReaderConfig#withMaxBufSize}, and {$zioBlocksConfigs.WriterConfig#withPreferredBufSize}")

  val zioJson: ComparedOptions = ComparedOptions(
    codecs = "By annotations, or by an implicit <code>JsonCodecConfiguration</code>",
    names = "{@zio.json.jsonMemberNames} or {zio.json.JsonCodecConfiguration#fieldNameMapping}",
    name = "{@zio.json.jsonField}",
    discriminator = "{@zio.json.jsonDiscriminator} and {@zio.json.jsonHintNames}",
    unknown = "{@zio.json.jsonNoExtraFields} or {zio.json.JsonCodecConfiguration#allowExtraFields}",
    output = "{@zio.json.jsonExplicitNull} and {@zio.json.jsonExplicitEmptyCollections}",
    digits = "Fixed limit, 256 bits for <code>BigInt</code>",
    indentation = "{zio.json.package$EncoderOps#toJsonPretty=toJsonPretty}")

  private val zioSchema = "zio.schema.codec.JsonCodec$Configuration"
  val zioSchemaJson: ComparedOptions = ComparedOptions(
    codecs = "At runtime, by <code>JsonCodec.Configuration</code> and annotations",
    names = s"{$zioSchema#fieldNameFormat}",
    name = "{@zio.schema.annotation.fieldName}",
    discriminator = s"{$zioSchema#discriminatorSettings}",
    unknown = s"{@zio.schema.annotation.rejectExtraFields} or {$zioSchema#rejectExtraFields}",
    output = s"{$zioSchema#explicitNulls} and {$zioSchema#explicitEmptyCollections}",
    digits = "Fixed limit, 256 bits for <code>BigInt</code>",
    indentation = "<code>indent</code> of {zio.json.JsonEncoder#encodeJson=encodeJson}")

  /** Shows names as code, and fails if they are absent in libraries, so the page can't be outdated after updates. */
  def html(text: String): String = "\\{(@?)([^}#=]+)(#[^}=]+)?(=[^}]+)?}".r.replaceAllIn(text, m => {
    val Seq(at, name, member, shown) = m.subgroups.map(x => if (x eq null) "" else x.replaceFirst("^[#=]", ""))
    val classes = Seq(name, s"$name$$").flatMap { x =>
      try Some(Class.forName(x, false, getClass.getClassLoader))
      catch { case _: ClassNotFoundException => None }
    }
    val members = classes.flatMap(x => x.getMethods.map(_.getName) ++ x.getFields.map(_.getName))
    if (classes.isEmpty || (member.nonEmpty && !members.contains(member))) {
      sys.error(s"The option was not found: ${m.matched}")
    }
    val simpleName = name.stripSuffix("$").split("[.$]").last
    val code =
      if (shown.nonEmpty) shown
      else if (member.nonEmpty) s"$simpleName.$member"
      else at + simpleName
    // Long names can be broken between words
    Matcher.quoteReplacement(s"<code>${escape(code).replaceAll("(?<=[a-z.])(?=[A-Z])", "<wbr>")}</code>")
  })
}
