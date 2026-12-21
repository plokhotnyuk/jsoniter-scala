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

package com.github.plokhotnyuk.jsoniter_scala.benchmark

import microbench.{run, suite}

object Main {
  def main(args: Array[String]): Unit = run(args)(
    suite[ArrayOfBigDecimalsReading],
    suite[ArrayOfBigDecimalsWriting],
    suite[ArrayOfBigIntsReading],
    suite[ArrayOfBigIntsWriting],
    suite[ArrayOfBooleansReading],
    suite[ArrayOfBooleansWriting],
    suite[ArrayOfBytesReading],
    suite[ArrayOfBytesWriting],
    suite[ArrayOfCharsReading],
    suite[ArrayOfCharsWriting],
    suite[ArrayOfDecimal64sReading],
    suite[ArrayOfDecimal64sWriting],
    suite[ArrayOfDoublesReading],
    suite[ArrayOfDoublesWriting],
    suite[ArrayOfDurationsReading],
    suite[ArrayOfDurationsWriting],
    suite[ArrayOfEnumADTsReading],
    suite[ArrayOfEnumADTsWriting],
    suite[ArrayOfEnumsReading],
    suite[ArrayOfEnumsWriting],
    suite[ArrayOfFloatsReading],
    suite[ArrayOfFloatsWriting],
    suite[ArrayOfInstantsReading],
    suite[ArrayOfInstantsWriting],
    suite[ArrayOfIntsReading],
    suite[ArrayOfIntsWriting],
    suite[ArrayOfJavaEnumsReading],
    suite[ArrayOfJavaEnumsWriting],
    suite[ArrayOfLocalDateTimesReading],
    suite[ArrayOfLocalDateTimesWriting],
    suite[ArrayOfLocalDatesReading],
    suite[ArrayOfLocalDatesWriting],
    suite[ArrayOfLocalTimesReading],
    suite[ArrayOfLocalTimesWriting],
    suite[ArrayOfLongsReading],
    suite[ArrayOfLongsWriting],
    suite[ArrayOfMonthDaysReading],
    suite[ArrayOfMonthDaysWriting],
    suite[ArrayOfOffsetDateTimesReading],
    suite[ArrayOfOffsetDateTimesWriting],
    suite[ArrayOfOffsetTimesReading],
    suite[ArrayOfOffsetTimesWriting],
    suite[ArrayOfPeriodsReading],
    suite[ArrayOfPeriodsWriting],
    suite[ArrayOfShortsReading],
    suite[ArrayOfShortsWriting],
    suite[ArrayOfUUIDsReading],
    suite[ArrayOfUUIDsWriting],
    suite[ArrayOfYearMonthsReading],
    suite[ArrayOfYearMonthsWriting],
    suite[ArrayOfYearsReading],
    suite[ArrayOfYearsWriting],
    suite[ArrayOfZoneIdsReading],
    suite[ArrayOfZoneIdsWriting],
    suite[ArrayOfZoneOffsetsReading],
    suite[ArrayOfZoneOffsetsWriting],
    suite[ArrayOfZonedDateTimesReading],
    suite[ArrayOfZonedDateTimesWriting],
    suite[ArraySeqOfBooleansReading],
    suite[ArraySeqOfBooleansWriting],
    suite[Base16Reading],
    suite[Base16Writing],
    suite[Base64Reading],
    suite[Base64Writing],
    suite[BigDecimalReading],
    suite[BigDecimalWriting],
    suite[BigIntReading],
    suite[BigIntWriting],
    suite[BitSetReading],
    suite[BitSetWriting],
    suite[ExtractFieldsReading],
    suite[GeoJSONReading],
    suite[GeoJSONWriting],
    suite[GitHubActionsAPIReading],
    suite[GitHubActionsAPIWriting],
    suite[GoogleMapsAPIPrettyPrinting],
    suite[GoogleMapsAPIReading],
    suite[GoogleMapsAPIWriting],
    suite[IntMapOfBooleansReading],
    suite[IntMapOfBooleansWriting],
    suite[ListOfBooleansReading],
    suite[ListOfBooleansWriting],
    suite[LongMapOfBooleansReading],
    suite[LongMapOfBooleansWriting],
    suite[MapOfIntsToBooleansReading],
    suite[MapOfIntsToBooleansWriting],
    suite[MissingRequiredFieldsReading],
    suite[MutableBitSetReading],
    suite[MutableBitSetWriting],
    suite[MutableLongMapOfBooleansReading],
    suite[MutableLongMapOfBooleansWriting],
    suite[MutableMapOfIntsToBooleansReading],
    suite[MutableMapOfIntsToBooleansWriting],
    suite[MutableSetOfIntsReading],
    suite[MutableSetOfIntsWriting],
    suite[NestedStructsReading],
    suite[NestedStructsWriting],
    suite[OpenRTBReading],
    suite[OpenRTBWriting],
    suite[SetOfIntsReading],
    suite[SetOfIntsWriting],
    suite[StringOfAsciiCharsReading],
    suite[StringOfAsciiCharsWriting],
    suite[StringOfEscapedCharsReading],
    suite[StringOfEscapedCharsWriting],
    suite[StringOfNonAsciiCharsReading],
    suite[StringOfNonAsciiCharsWriting],
    suite[TwitterAPIReading],
    suite[TwitterAPIWriting],
    suite[VectorOfBooleansReading],
    suite[VectorOfBooleansWriting]
  )
}
