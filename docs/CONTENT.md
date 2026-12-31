# Content sources and verification

## Quran

The [Tanzil Project](https://tanzil.net/) supplies the [Uthmani text, version 1.1](https://tanzil.net/download/) and [chapter and page metadata](https://tanzil.net/docs/Quran_Metadata). The original text includes the full copyright and distribution notice. See [Tanzil’s text license](https://tanzil.net/docs/Text_License) and [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). Preserve verbatim text, attribution, links and notices. The reader links to Tanzil. It displays the verse string as supplied, including any opening basmala. Search uses chapter labels only.

The bundled files are losslessly compressed. Android packaging removes the gzip extension. The loader checks SHA-256 over the original bytes, all 114 chapter lengths, 6,236 sequential identifiers and 604 page starts. A mismatch blocks reading. The desktop check independently parses the originals. These checks detect changes to this snapshot. They do not independently certify a religious edition.

| Source | SHA-256 of uncompressed original |
| --- | --- |
| [Text with identifiers](https://tanzil.net/pub/download/index.php?quranType=uthmani&outType=txt-2&agree=true) | `bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8` |
| [Metadata](https://tanzil.net/res/text/metadata/quran-data.xml) | `8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a` |

## Remembrance

The built-in Sebha and morning and evening lists use the existing Thakkir collections, including their source labels and repetition goals. The first four passages of each daily list come from the verified reader. Post-prayer counters follow [Muslim 591](https://sunnah.com/muslim:591) and [Muslim 597a](https://sunnah.com/muslim:597a). Review wording, references and targets with a qualified reviewer before production distribution.

## Adhan

[Muslim calling to prayer](https://commons.wikimedia.org/wiki/File:Muslim_calling_to_prayer.ogg) by Aishatu98, [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Unmodified Ogg field recording, packaged as `res/raw/adhan.ogg`. SHA-256 is `3b350bc210d657727578ed977e32323c06b63c2088c3ebcea9fc9afb7d487702`. This is a single general call, without a Fajr-specific variant. Android controls notification playback. The in-app preview uses the whole recording.

The prayer calculation library has a [separate software license](../ADHAN-LICENSE.txt).
