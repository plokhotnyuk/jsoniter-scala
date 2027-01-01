# Tutorials

Learn by doing. Each tutorial builds one small program, step by step.

New here? Start with the first one. Then go on in this order, or pick what you need.

Some snippets show errors on purpose. To run all snippets of a tutorial as one script, wrap ones that throw by
`scala.util.Try`, and remove ones that don't compile.

<div class="list">

1. [Getting started](getting-started.md)\
   Derive your first codec, then write and read orders of a small shop.
2. [Use compile-time configuration](compile-time-configuration.md)\
   Rename fields, write default values, and reject unknown fields.
3. [Use runtime configuration](runtime-configuration.md)\
   Print readable JSON, and tune errors and buffers for each call.
4. [Derive codecs for algebraic data types](algebraic-data-types.md)\
   Write enums and sealed traits, and read them back.
5. [Use the derives keyword](derives-keyword.md)\
   Keep a codec together with the definition of its type.
6. [Parse streams of JSON values and huge JSON arrays](streams.md)\
   Write and read files that are larger than memory.
7. [Write custom value and key codecs](custom-codecs.md)\
   Handle JSON that no option can describe.
8. [Calculate with Decimal64](decimal64.md)\
   Calculate an invoice without rounding errors and allocations.
9. [Store optional values with Opt](opt.md)\
   Store optional fields without wrappers.

</div>

Already have a problem to solve? See [how-tos](../how-tos/index.md).
