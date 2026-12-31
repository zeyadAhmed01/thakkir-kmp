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

## Hadith and supplications

Source Arabic texts and reference numbers come from [Hadith API](https://github.com/fawazahmed0/hadith-api), revision label `1`, distributed with the [Unlicense](../androidApp/src/main/assets/licenses/hadith-api.txt). No translations, modern commentaries or grades are bundled. The app displays the Arabic record with its original identifier. Source numbering can differ from printed editions. Some records have no section number.

| Source snapshot | Arabic records | SHA-256 of source JSON |
| --- | ---: | --- |
| [Sahih al-Bukhari](https://raw.githubusercontent.com/fawazahmed0/hadith-api/1/editions/ara-bukhari.min.json) | 7,580 | `f887d8724f75fb6e1d5d29342a173af5346ad9b933173c85e6e3cb570063ea33` |
| [Sahih Muslim](https://raw.githubusercontent.com/fawazahmed0/hadith-api/1/editions/ara-muslim.min.json) | 7,360 | `2cb296f3455ff8a3da9f6a0ca3de75da675788b2fb446ad316df297838e48217` |

To reproduce the data locally, place those two files in a directory and run `node tools/prepare-hadith.mjs <directory>` from the project root. The script refuses a changed source digest. It keeps each record containing Arabic script and writes its ID, section and text to two gzip parts per collection. The reader checks all four uncompressed hashes before display. Only the search index normalizes Arabic letters, digits and vowel marks.

Supplications contains 40 whole verses from the verified Tanzil reader, 106 entries in Bukhari's Invocations section and 124 entries in Muslim's remembrance and supplication section. These sections include related narrations. This edition replaces the legacy Hisn compilation, whose distribution terms were unclear. Review the content with qualified reviewers before publication as a religious reference.

## Candidate verification

The application uses Android system typefaces. No font files are redistributed. The launcher mark is drawn with vector paths. The [offline notices](../androidApp/src/main/assets/licenses) include the project and dependency licenses, content credits, Tanzil notice and recording attribution. The root MIT license applies to original project code and documentation only.

The Phase 5 check compares selected strings with the bundled Arabic records using a normalized search form. It never rewrites the source records. These references use the packaged API identifiers, which can differ from numbers displayed in the prayer screen.

| Item | Bundled record |
| --- | --- |
| Sebha 8 and 16 | Bukhari 7563 and 6326 |
| Sebha 12 and daily item 22 in each list | Muslim 6913 |
| Closing post-prayer formula and repetition counts | Muslim 1352 |
| Seeking forgiveness three times | Muslim 1334 |

Arabic spelling and punctuation were corrected in Sebha items 2, 7, 9, 10, 11 and 14. Existing IDs, saved counts and targets are unchanged. A phrase match does not validate its context, suggested frequency, translation or time of day. For example, daily item 22 appears in both lists. A qualified reviewer should check the evening assignment separately. Treat Sebha goals as adjustable tracking defaults. The inherited source labels and all daily prescriptions still require human review.
