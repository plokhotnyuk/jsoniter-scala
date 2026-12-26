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

package com.github.plokhotnyuk.jsoniter_scala.benchmark.json

import com.github.plokhotnyuk.jsoniter_scala.core._
import com.github.plokhotnyuk.jsoniter_scala.decimal64.Decimal64
import com.github.plokhotnyuk.jsoniter_scala.macros.JsonCodecMaker
import com.github.plokhotnyuk.jsoniter_scala.opt._

// The same model as `OpenRTB`, but with `Opt` instead of `Option`, `IArray` instead of `List`, and `Decimal64` instead of
// `Double`.
//
// Results of `jsoniterScala` on Apple M5 Pro with 6 + 12 cores (medians of 3 forks, 2026-12-26).
//
// Throughput and allocations per operation vs. `OpenRTB` with 1 thread:
//
//            | JDK 25 | GraalVM CE 25 | Allocations
//   Reading  | +11%   | +5%           | -16%
//   Writing  | +20%   | +8%           | the same (the returned array only)
//
// Throughput with 6 / 18 threads vs. 1 thread, allocations per operation are the same for any number of threads:
//
//                                     | JDK 25       | GraalVM CE 25
//   Reading, `OpenRTB`                | 5.6x / 8.8x  | 5.1x / 8.1x
//   Reading, `OpenRTBOpt`             | 5.2x / 9.7x  | 5.1x / 9.5x
//   Writing, `OpenRTB`                | 5.1x / 11.3x | 4.7x / 11.3x
//   Writing, `OpenRTBOpt`             | 5.2x / 11.2x | 4.8x / 9.8x
//   Writing, `OpenRTBOpt` (prealloc.) | 5.4x / 12.2x | 5.1x / 12.4x
//
// Allocations limit scalability with 18 threads, because new objects are written through CPU caches to the shared memory. GC pauses
// take less than 0.5% of time. Results with 18 threads and of writing with 6 threads on GraalVM are noisy, except for `prealloc.`
object OpenRTBOpt {
  private val noBanners: IArray[Banner] = IArray.empty[Banner]
  private val noDeals: IArray[Deal] = IArray.empty[Deal]
  private val noImps: IArray[Imp] = IArray.empty[Imp]
  private val noInts: IArray[Int] = IArray.empty[Int]
  private val noMetrics: IArray[Metric] = IArray.empty[Metric]
  private val noSegments: IArray[Segment] = IArray.empty[Segment]
  private val noStrings: IArray[String] = IArray.empty[String]

  implicit val codec: JsonValueCodec[BidRequest] = JsonCodecMaker.make

  case class BidRequest(
    id: String,
    imp: IArray[Imp] = noImps,
    site: Opt[Site] = Opt.empty,
    app: Opt[App] = Opt.empty,
    device: Opt[Device] = Opt.empty,
    user: Opt[User] = Opt.empty,
    test: Int = 0,
    at: Int = 2,
    tmax: Opt[Int] = Opt.empty,
    wset: IArray[String] = noStrings,
    bset: IArray[String] = noStrings,
    allimps: Int = 0,
    cur: IArray[String] = noStrings,
    wlang: IArray[String] = noStrings,
    bcat: IArray[String] = noStrings,
    badv: IArray[String] = noStrings,
    bapp: IArray[String] = noStrings,
    source: Opt[Source] = Opt.empty,
    reqs: Opt[Reqs] = Opt.empty)

  case class Source(
    fd: Opt[Int] = Opt.empty,
    tid: Opt[String] = Opt.empty,
    pchain: Opt[String] = Opt.empty)

  case class Reqs(
    coppa: Int)

  case class Imp(
    id: String,
    metric: IArray[Metric] = noMetrics,
    banner: Opt[Banner] = Opt.empty,
    video: Opt[Video] = Opt.empty,
    audio: Opt[Audio] = Opt.empty,
    native: Opt[Native] = Opt.empty,
    pmp: Opt[Pmp] = Opt.empty,
    displaymanager: Opt[String] = Opt.empty,
    displaymanagerver: Opt[String] = Opt.empty,
    instl: Int = 0,
    tagid: Opt[String] = Opt.empty,
    bidfloor: Decimal64 = Decimal64.Zero,
    bidfloorcur: String = "USD",
    clickbrowser: Opt[Int] = Opt.empty,
    secure: Int = 0,
    iframebuster: IArray[String] = noStrings,
    exp: Opt[Int] = Opt.empty)

  case class Metric(
    `type`: String,
    value: Decimal64,
    vendor: Opt[String] = Opt.empty)

  case class Banner(
    format: Opt[Format] = Opt.empty,
    w: Opt[Int] = Opt.empty,
    h: Opt[Int] = Opt.empty,
    wmax: Opt[Int] = Opt.empty,
    hmax: Opt[Int] = Opt.empty,
    wmin: Opt[Int] = Opt.empty,
    hmin: Opt[Int] = Opt.empty,
    btype: IArray[Int] = noInts,
    battr: IArray[Int] = noInts,
    pos: Opt[Int] = Opt.empty,
    mimes: IArray[String] = noStrings,
    topframe: Opt[Int] = Opt.empty,
    expdir: IArray[Int] = noInts,
    api: IArray[Int] = noInts,
    id: Opt[String] = Opt.empty,
    vcm: Opt[Int] = Opt.empty)

  case class Video(
    mimes: IArray[String] = noStrings,
    minduration: Opt[Int] = Opt.empty,
    maxduration: Opt[Int] = Opt.empty,
    protocols: IArray[Int] = noInts,
    protocol: Opt[Int] = Opt.empty,
    w: Opt[Int] = Opt.empty,
    h: Opt[Int] = Opt.empty,
    startdelay: Opt[Int] = Opt.empty,
    placement: Opt[Int] = Opt.empty,
    linearity: Opt[Int] = Opt.empty,
    skip: Opt[Int] = Opt.empty,
    skipmin: Int = 0,
    skipafter: Int = 0,
    sequence: Opt[Int] = Opt.empty,
    battr: IArray[Int] = noInts,
    maxextended: Opt[Int] = Opt.empty,
    minbitrate: Opt[Int] = Opt.empty,
    maxbitrate: Opt[Int] = Opt.empty,
    boxingallowed: Int = 1,
    playbackmethod: IArray[Int] = noInts,
    playbackend: Opt[Int] = Opt.empty,
    delivery: IArray[Int] = noInts,
    pos: Opt[Int] = Opt.empty,
    companionad: IArray[Banner] = noBanners,
    api: IArray[Int] = noInts,
    companiontype: IArray[Int] = noInts)

  case class Audio(
    mimes: IArray[String] = noStrings,
    minduration: Opt[Int] = Opt.empty,
    maxduration: Opt[Int] = Opt.empty,
    protocols: IArray[Int] = noInts,
    startdelay: Opt[Int] = Opt.empty,
    sequence: Opt[Int] = Opt.empty,
    battr: IArray[Int] = noInts,
    maxextended: Opt[Int] = Opt.empty,
    minbitrate: Opt[Int] = Opt.empty,
    maxbitrate: Opt[Int] = Opt.empty,
    delivery: IArray[Int] = noInts,
    companionad: IArray[Banner] = noBanners,
    api: IArray[Int] = noInts,
    companiontype: IArray[Int] = noInts,
    maxseq: Opt[Int] = Opt.empty,
    feed: Opt[Int] = Opt.empty,
    stitched: Opt[Int] = Opt.empty,
    nvol: Opt[Int] = Opt.empty)

  case class Native(
    request: String,
    ver: Opt[String] = Opt.empty,
    api: IArray[Int] = noInts,
    battr: IArray[Int] = noInts)

  case class Format(
    w: Opt[Int] = Opt.empty,
    h: Opt[Int] = Opt.empty,
    wratio: Opt[Int] = Opt.empty,
    hratio: Opt[Int] = Opt.empty,
    wmin: Opt[Int] = Opt.empty)

  case class Pmp(
    private_auction: Int = 0,
    deals: IArray[Deal] = noDeals)

  case class Deal(
    id: String,
    bidfloor: Decimal64 = Decimal64.Zero,
    bidfloorcur: String = "USD",
    at: Opt[Int] = Opt.empty,
    wseat: IArray[String] = noStrings,
    wadomain: IArray[String] = noStrings)

  case class Site(
    id: Opt[String] = Opt.empty,
    name: Opt[String] = Opt.empty,
    domain: Opt[String] = Opt.empty,
    cat: IArray[String] = noStrings,
    sectioncat: IArray[String] = noStrings,
    pagecat: IArray[String] = noStrings,
    page: Opt[String] = Opt.empty,
    ref: Opt[String] = Opt.empty,
    search: Opt[String] = Opt.empty,
    mobile: Opt[Int] = Opt.empty,
    privacypolicy: Opt[Int] = Opt.empty,
    publisher: Opt[Publisher] = Opt.empty,
    content: Opt[Content] = Opt.empty,
    keywords: Opt[String] = Opt.empty)

  case class App(
    id: Opt[String] = Opt.empty,
    name: Opt[String] = Opt.empty,
    bundle: Opt[String] = Opt.empty,
    domain: Opt[String] = Opt.empty,
    storeurl: Opt[String] = Opt.empty,
    cat: IArray[String] = noStrings,
    sectioncat: IArray[String] = noStrings,
    pagecat: IArray[String] = noStrings,
    ver: Opt[String] = Opt.empty,
    privacypolicy: Opt[Int] = Opt.empty,
    paid: Opt[Int] = Opt.empty,
    publisher: Opt[Publisher] = Opt.empty,
    content: Opt[Content] = Opt.empty,
    keywords: Opt[String] = Opt.empty)

  case class Publisher(
    id: Opt[String] = Opt.empty,
    name: Opt[String] = Opt.empty,
    cat: IArray[String] = noStrings,
    domain: Opt[String] = Opt.empty)

  case class Content(
    id: Opt[String] = Opt.empty,
    episode: Opt[Int] = Opt.empty,
    title: Opt[String] = Opt.empty,
    series: Opt[String] = Opt.empty,
    season: Opt[String] = Opt.empty,
    artist: Opt[String] = Opt.empty,
    genre: Opt[String] = Opt.empty,
    album: Opt[String] = Opt.empty,
    isrc: Opt[String] = Opt.empty,
    producer: Opt[Producer] = Opt.empty,
    url: Opt[String] = Opt.empty,
    cat: IArray[String] = noStrings,
    prodq: Opt[Int] = Opt.empty,
    videoquality: Opt[Int] = Opt.empty,
    context: Opt[Int] = Opt.empty,
    contentrating: Opt[String] = Opt.empty,
    userrating: Opt[String] = Opt.empty,
    qagmediarating: Opt[Int] = Opt.empty,
    keywords: Opt[String] = Opt.empty,
    livestream: Opt[Int] = Opt.empty,
    sourcerelationship: Opt[Int] = Opt.empty,
    len: Opt[Int] = Opt.empty,
    language: Opt[String] = Opt.empty,
    embeddable: Opt[Int] = Opt.empty,
    data: Opt[Data] = Opt.empty)

  case class Producer(
    id: Opt[String] = Opt.empty,
    name: Opt[String] = Opt.empty,
    cat: IArray[String] = noStrings,
    domain: Opt[String] = Opt.empty)

  case class Device(
    ua: Opt[String] = Opt.empty,
    geo: Opt[Geo] = Opt.empty,
    dnt: Opt[Int] = Opt.empty,
    lmt: Opt[Int] = Opt.empty,
    ip: Opt[String] = Opt.empty,
    devicetype: Opt[Int] = Opt.empty,
    make: Opt[String] = Opt.empty,
    model: Opt[String] = Opt.empty,
    os: Opt[String] = Opt.empty,
    osv: Opt[String] = Opt.empty,
    hwv: Opt[String] = Opt.empty,
    h: Opt[Int] = Opt.empty,
    w: Opt[Int] = Opt.empty,
    ppi: Opt[Int] = Opt.empty,
    pxratio: Opt[Decimal64] = Opt.empty,
    js: Opt[Int] = Opt.empty,
    geofetch: Opt[Int] = Opt.empty,
    flashver: Opt[String] = Opt.empty,
    language: Opt[String] = Opt.empty,
    carrier: Opt[String] = Opt.empty,
    mccmnc: Opt[String] = Opt.empty,
    connectiontype: Opt[Int] = Opt.empty,
    ifa: Opt[String] = Opt.empty,
    didsha1: Opt[String] = Opt.empty,
    didmd5: Opt[String] = Opt.empty,
    dpidsha1: Opt[String] = Opt.empty,
    dpidmd5: Opt[String] = Opt.empty,
    macsha1: Opt[String] = Opt.empty,
    macmd5: Opt[String] = Opt.empty)

  case class Geo(
    lat: Opt[Decimal64] = Opt.empty,
    lon: Opt[Decimal64] = Opt.empty,
    `type`: Opt[Int] = Opt.empty,
    accuracy: Opt[Int] = Opt.empty,
    lastfix: Opt[Int] = Opt.empty,
    ipservice: Opt[Int] = Opt.empty,
    country: Opt[String] = Opt.empty,
    region: Opt[String] = Opt.empty,
    regionfips104: Opt[String] = Opt.empty,
    metro: Opt[String] = Opt.empty,
    city: Opt[String] = Opt.empty,
    zip: Opt[String] = Opt.empty,
    utcoffset: Opt[String] = Opt.empty)

  case class User(
    id: Opt[String] = Opt.empty,
    buyeruid: Opt[String] = Opt.empty,
    yob: Opt[Int] = Opt.empty,
    gender: Opt[String] = Opt.empty,
    keywords: Opt[String] = Opt.empty,
    customdata: Opt[String] = Opt.empty,
    geo: Opt[Geo] = Opt.empty,
    data: Opt[Data] = Opt.empty)

  case class Data(
    id: Opt[String] = Opt.empty,
    name: Opt[String] = Opt.empty,
    segment: IArray[Segment] = noSegments)

  case class Segment(
    id: Opt[String] = Opt.empty,
    name: Opt[String] = Opt.empty,
    value: Opt[String] = Opt.empty)
}
