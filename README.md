# ph-css

<!-- ph-badge-start -->
[![Sonatype Central](https://maven-badges.sml.io/sonatype-central/com.helger/ph-css-parent-pom/badge.svg)](https://maven-badges.sml.io/sonatype-central/com.helger/ph-css-parent-pom/)
[![javadoc](https://javadoc.io/badge2/com.helger/ph-css/javadoc.svg)](https://javadoc.io/doc/com.helger/ph-css)

> If this project saved you some time or made your day a little easier, a star would mean a lot — it helps others find it too.
<!-- ph-badge-end -->

Java-based CSS 3 parser and builder.
The Maven plugin to compress CSS files at build time is located in sub-module `ph-csscompress-maven-plugin` and described further down.

`ph-css` has no logic for applying CSS onto HTML elements. This page shows some basic code examples that can be used to use the library. All snippets are free for any use.

`ph-css` and `ph-csscompress-maven-plugin` are both licensed under the **Apache 2.0 license**.

`ph-css` is used as a part of [Apache JMeter 3](https://github.com/apache/jmeter) :)

# Maven usage

Add the following to your pom.xml to use this artifact, replacing `x.y.z` with the latest version:

```xml
<dependency>
  <groupId>com.helger</groupId>
  <artifactId>ph-css</artifactId>
  <version>x.y.z</version>
</dependency>
```

To build `ph-css` from source, Maven 3.x is required. Any Maven version below does **NOT** work! 

# Documentation

As ph-css is mainly concerned about the grammatical structure of CSS, the main classes are for reading and writing CSS. Additionally it offers the possibility to traverse the elements in a CSS and make modifications on them.

## Coding paradigms used

Please look at my personal [Coding Styleguide](https://github.com/phax/meta/blob/master/CodingStyleguide.md) for the naming conventions used in this project.
  
## Basic Classes

A complete stylesheet is represented as an instance of `com.helger.css.decl.CascadingStyleSheet`. There is no difference between CSS 2.1 and CSS 3.0 instances. The class `com.helger.css.decl.CascadingStyleSheet` contains all top-level rules that may be present in a CSS:

* Import rules (`@import`) - `com.helger.css.decl.CSSImportRule`
* Namespace rules (`@namespace`) - `com.helger.css.decl.CSSNamespaceRule`
* Style rules (e.g. `div{color:red;}`) - `com.helger.css.decl.CSSStyleRule`
* Page rules (`@page`) - `com.helger.css.decl.CSSPageRule`
* Media rules (`@media`) - `com.helger.css.decl.CSSMediaRule`
* Font face rules (`@font-face`) - `com.helger.css.decl.CSSFontFaceRule`
* Keyframes rules (`@keyframes`) - `com.helger.css.decl.CSSKeyframesRule`
* Viewport rules (`@viewport`) - `com.helger.css.decl.CSSViewportRule`
* Supports rules (`@supports`) - `com.helger.css.decl.CSSSupportsRule`
* Layer rules (`@layer`) - `com.helger.css.decl.CSSLayerRule`
* Any other unknown rules (`@foo`) - `com.helger.css.decl.CSSUnknownRule`

## CSS reading

ph-css contains two different possibilities to read CSS data:

* Reading a complete CSS file can be achieved using `com.helger.css.reader.CSSReader`. The result in this case will be an instance of `com.helger.css.decl.CascadingStyleSheet`.
 * Reading only a list of style information (as e.g. present in an HTML `style` element) can be achieved using `com.helger.css.reader.CSSReaderDeclarationList`. The result in this case will be an instance of `com.helger.css.decl.CSSDeclarationList`. 

Both reading classes support the reading from either a `java.io.File`, a `java.io.Reader`, a `com.helger.commons.io.IInputStreamProvider` or a `String`. The reason why `java.io.InputStream` is not supported directly is because internally the stream is passed twice - first to determine a potentially available charset and second to read the content with the correctly determined charset. That's why an `IInputStreamProvider` must be used, that creates 2 unique input streams!

**Note:** reading from a `String` is possible in two different ways: one that requires a charset and one that doesn't. The version with the charset treats the `String` as if it was created from a byte array and tries to determine the charset like any other byte array based version. The version without a charset assumes that the `String` was already created with the correct charset, and any `@charset` rule contained in the CSS is ignored.

Since v3.8.2 the class `com.helger.css.reader.CSSReaderSettings` is present and encapsulates the CSS version, the fallback charset, the recoverable error handler (see below) and the unrecoverable error handler (also see below) in one settings object. This settings object can be used for multiple invocations of `CSSReader` and `CSSReaderDeclarationList`.

### Recoverable Errors
ph-css differentiates between recoverable errors and unrecoverable errors. An example for a recoverable error is e.g. an `@import` rule in the wrong place or a missing closing bracket within a style declaration. For recoverable errors a special handler interface `com.helger.css.reader.errorhandler.ICSSParseErrorHandler` is present. You can pass an implementation of this error handler to the CSS reader (see above). The following implementations are present by default (all residing in package `com.helger.css.reader.errorhandler`):

* `DoNothingCSSParseErrorHandler` - silently ignoring all recoverable errors
* `LoggingCSSParseErrorHandler` - logging all recoverable errors to an SLF4J logger
* `ThrowingCSSParseErrorHandler` - throws a `com.helger.css.parser.ParseException` in case of a recoverable error which is afterwards handled by the unrecoverable error handler (see below). This can be used to enforce handling only 100% valid CSS files. This is the default setting, if no error handler is specified during reading.
* `CollectingCSSParseErrorHandler` - collects all recoverable errors into a list of `com.helger.css.reader.errorhandler.CSSParseError` instances for later evaluation. 

Some error handlers can be nested so that a combination of a logging handler and a collecting handler can easily be achieved like:

```java
new CollectingCSSParseErrorHandler (new LoggingCSSParseErrorHandler ())
```

`DoNothingCSSParseErrorHandler` and `ThrowingCSSParseErrorHandler` cannot be nested because it makes no sense.

Both `CSSReader` and `CSSReaderDeclarationList` have the possibility to define a default recoverable error handler using the method `setDefaultParseErrorHandler(ICSSParseErrorHandler)`. If a reading method is invoked without an explicit `ICSSParseErrorHandler` than this default error handler is used. 

### Unrecoverable Errors

In case of an unrecoverable error, the underlying parser engine of JavaCC throws a `com.helger.css.parser.ParseException`. This exception contains all the necessary information on where the error occurred. In case of such an unrecoverable error, the result of the reading will always be `null` and the exception is not automatically propagated to the caller. To explicitly get notified when such a parse error occurs, the handler interface `com.helger.css.handler.ICSSParseExceptionCallback` is available. The available implementations are (all residing in package `com.helger.css.handler`):

* `DoNothingCSSParseExceptionHandler` - silently ignore all unrecoverable errors
* `LoggingCSSParseExceptionHandler` - log all unrecoverable errors to an SLF4J logger 

As there is at most one unrecoverable error per parse there is no collecting implementation of an `ICSSParseExceptionCallback` available. If it is desired to propagate the Exception to the caller you need to implement your own `ICSSParseExceptionCallback` subclass that throws an unchecked exception (one derived from `RuntimeException`). Example:

```java
  final ICSSParseExceptionCallback aThrowingExceptionHandler = new ICSSParseExceptionCallback () {
    public void onException (final ParseException ex) {
      throw new IllegalStateException ("Failed to parse CSS", ex);
    }
  };
```

Both `CSSReader` and `CSSReaderDeclarationList` have the possibility to define a default unrecoverable error handler using the method `setDefaultParseExceptionHandler(ICSSParseExceptionCallback)`. If a reading method is invoked without an explicit `ICSSParseExceptionCallback` than this default exception handler is used. 

## CSS iteration/visiting

Once a CSS file was successfully read, it can easily be iterated using the class `com.helger.css.decl.visit.CSSVisitor`. It requires a valid instance of `com.helger.css.decl.CascadingStyleSheet` as well as an implementation of `com.helger.css.decl.visit.ICSSVisitor`. The `CascadingStyleSheet` can be acquired either by reading from a file/stream or by creating a new one from scratch. For the `ICSSVisitor` it is recommended to use the class `com.helger.css.decl.visit.DefaultCSSVisitor` as the base class - this class contains empty implementations of all methods defined in the `ICSSVisitor` interface. To visit all declarations (e.g. `color:red;`) it is sufficient to simply override the method `public void onDeclaration (@Nonnull final CSSDeclaration aDeclaration)`. For details please have a look at the JavaDocs of `ICSSVisitor`. To start the visiting call `CSSVisitor.visitCSS (CascadingStyleSheet, ICSSVisitor)`.

A special visitor is present for URLs. URLs can occur on several places in CSS files, especially in the `@import` rules and within declarations (like in `background-image: url(../images/bg.gif)`). Therefore a special interface `com.helger.css.decl.visit.ICSSUrlVisitor` together with the empty default implementation `com.helger.css.decl.visit.DefaultCSSUrlVisitor` is provided. So to visit all URLs within a CSS call `CSSVisitor.visitCSSUrl(CascadingStyleSheet, ICSSUrlVisitor)`.
Since v6.2.3 the URL visitor recursively descends into expression members (see [issue #59](https://github.com/phax/ph-css/issues/59)). 

For modifying URLs (e.g. to adopt paths to a different environment) a special base class `com.helger.css.decl.visit.AbstractModifyingCSSUrlVisitor` is available. It offers the abstract method `protected abstract String getModifiedURI (@Nonnull String sURI)` to modify a URL and write the result back into the original `CascadingStyleSheet`. An example of how this can be used, can be found in the test method `com.helger.css.decl.visit.CSSVisitorDeclarationListTest.testModifyingCSSUrlVisitor ()`.

**Note**: it is safe to modify a CSS while iterating it, but only changes affecting children of the current node may be considered during the same iteration run.

## CSS writing

CSS writing is performed with the class `com.helger.css.writer.CSSWriter`. The most basic settings can be passed either directly to the constructor or using an instance of `com.helger.css.writer.CSSWriterSettings` which offers a quite find grained control of the output process. To write the content of a `CascadingStyleSheet` or any `ICSSWriteable` to an arbitrary `java.io.Writer`, the method `writeCSS` is what you need. If you want the CSS serialized to a `String` the shortcut method `getCSSAsString` is available. For the remaining configuration methods please check the JavaDoc.

By default all CSS code is pretty-printed. To create a minified version of the CSS code call `setOptimizedOutput (true)` and `setRemoveUnnecessaryCode (true)` on your `CSSWriterSettings` object.

## Data URL handling

Data URLs are URLs that directly contain the content inline. A regular use case is referencing small images directly inside a CSS. During CSS parsing no special handling for data URLs is added. Instead they are stored in a `String` like any other URL.

To special handle data URLs the class `com.helger.css.utils.CSSDataURLHelper` offers the possibility to check if a URL is a data URL via `public static boolean isDataURL (String)`. If this method returns `true` the method `public static CSSDataURL parseDataURL (String)` can be used to extract all the information contained in the data URL. This method returns `null` if the passed URL is not a data URL.  

## Shorthand property handling

A *CSS shorthand property* is a property that consists of multiple values. Classical examples are `margin` or `border`. ph-css contains support for selected shorthand properties. All shorthand related classes can be found in package `com.helger.css.decl.shorthand`. The supported shorthand properties are:

* `background`
* `font`
* `border`
* `border-top`
* `border-right`
* `border-bottom`
* `border-left`
* `border-width`
* `border-style`
* `border-color`
* `margin`
* `padding`
* `outline`
* `list-style`

All of these shorthand properties are registered in class `CSSShortHandRegistry` and you can manually register your own shorthand descriptors. The `CSSShortHandRegistry` allows you to split a single `CSSDeclaration` like `border:1px dashed` into the corresponding "sub-declarations":

```java
  // Parse a dummy declaration
  final CSSDeclaration aDecl = CSSReaderDeclarationList.readFromString ("border:1px dashed").getDeclarationAtIndex (0);

  // Get the Shorthand descriptor for "border"    
  final CSSShortHandDescriptor aSHD = CSSShortHandRegistry.getShortHandDescriptor (ECSSProperty.BORDER);

  // And now split it into pieces
  final List <CSSDeclaration> aSplittedDecls = aSHD.getSplitIntoPieces (aDecl);
```

In the above example, `aSplittedDecls` will contain 3 elements with the following content:

* `border-width:1px`
* `border-style:dashed`
* `border-color:black` 

Even though no color value was provided, the default value `black` is returned. For all "sub-declarations", sensible default values are defined.

### Box-model shorthand compaction (optimized output)

Since v8.2.1, the box-model shorthand properties (`margin`, `padding`, `border-width`, `border-style`, `border-color`) collapse redundant values when the writer runs with `setOptimizedOutput(true)`. Formatted output is unchanged. The compaction follows the standard CSS rules for 1/2/3/4-value notation:

* `padding: 10px 10px 10px 10px` &rarr; `padding:10px`
* `margin: 10px 20px 10px 20px` &rarr; `margin:10px 20px`
* `border-color: red green blue green` &rarr; `border-color:red green blue`

The hook is generic: any descriptor registered in `CSSShortHandRegistry` can override `CSSShortHandDescriptor.getOptimizedExpression` to participate in optimized-write rewriting.

## CSS utilities

ph-css contains a multitude of small utility class covering different aspects of CSS
* `com.helger.css.utils.CSSColorHelper` contains methods to read and write the different types of CSS color values (rgb, rgba, hsl, hsla and hex value)
* `com.helger.css.utils.ECSSColor` contains the basic CSS colors as an enumeration
* `com.helger.css.ECSSUnit` contains all the default CSS units (like. `px` or `em`)
* `com.helger.css.utils.CSSNumberHelper` contains methods for handling the combination of numeric values and units.
* `com.helger.css.utils.CSSRectHelper` contains methods for handling CSS `rect` values.
* `com.helger.css.tools.MediaQueryTools` provides shortcut methods for wrapping a complete `CascadingStyleSheet` in one or more media queries

# Code Examples

* [Reading a CSS 3.0 file](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiReadCSS.java)
* [Writing a CSS 3.0 file](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiWriteCSS.java)
* [Creating a @font-face rule from scratch](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiCreateFontFaceRule.java)
* The code creates a CSS @font-face rule that looks like this:
    ```css    
    @font-face {
      font-family: "Your typeface";
      src: url("path/basename.eot");
      src: local("local font name"),
           url("path/basename.woff") format("woff"),
           url("path/basename.otf") format("opentype"),
           url("path/basename.svg#filename") format("svg");
    }
    ```
* [Read the CSS content of a HTML style attribute](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiReadFromHtml.java)
    * Reads the CSS content of `sStyle` as CSS 3.0 and creates a `CSSDeclarationList` from it
* [Visiting all declarations contained in an HTML style attribute](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiVisitFromHtml.java)
    * Similar to the above example, but visiting all declarations and printing them on stdout. Two different approaches are shown: first all declarations are retrieved via the native API, and second a custom visitor is used to determine all declarations. The result of this method looks like this:
    ```
    color: red (not important)
    background: fixed (important)
    ```
* [Visit all URLs contained in a CSS](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiVisitUrls.java)
    * Read a CSS from a String and than extracts all contained URLs. The output looks like this:
    ```
    Import: foobar.css - source location reaches from [1/1] up to [1/21]
    background - references: a.gif - source location reaches from [2/22] up to [2/31]
    background-image - references: /my/folder/b.gif - source location reaches from [3/25] up to [3/47]
    ``` 
* [Visit all URLs (incl.data URLs) contained in a CSS](https://github.com/phax/ph-css/blob/master/ph-css/src/test/java/com/helger/css/supplementary/wiki/WikiVisitDataUrls.java)
    * Read a CSS from a String and than extracts all contained URLs with special focus on data URLs. The output looks like this:
    ```
    Import: /folder/foobar.css
    background - references data URL with 158 bytes of content
    background-image - references regular URL: /my/folder/b.gif
    ```

# Known shortcomings
The following list gives an overview of known shortcomings in ph-css

* Escaped characters (like \26) are not interpreted correctly.

# ph-csscompress-maven-plugin

A Maven plugin to compress CSS files at build time using ph-css.

It requires Java 17 and Maven 3.x to run.

## Maven configuration

Replace `x.y.z` with the version you want to use.

```xml
      <plugin>
        <groupId>com.helger.maven</groupId>
        <artifactId>ph-csscompress-maven-plugin</artifactId>
        <version>x.y.z</version>
        <executions>
          <execution>
            <goals>
              <goal>csscompress</goal>
            </goals>
          </execution>
        </executions>
        <configuration>
          <forceCompress>false</forceCompress>
          <removeUnnecessaryCode>true</removeUnnecessaryCode>
          <quoteURLs>true</quoteURLs>
          <verbose>true</verbose>
          <sourceDirectory>${basedir}/src/main/resources</sourceDirectory>
        </configuration>
      </plugin>
```

Configuration items are:

* `File` **sourceDirectory**  
   The directory where the source CSS files reside. It must be an existing directory.  
   Defaults to `${basedir}/src/main/resources`
* `File` **targetDirectory**  
   The directory where the taget CSS files reside. If the directory is not existig, it is created.  
   Defaults to the source directory
* `boolean` **recursive**  
   Should all directories be scanned recursively for CSS files to compress? 
   Defaults to `true`
* `boolean` **removeUnnecessaryCode**  
   Should unnecessary code be removed (e.g. rules without declarations)? 
   Defaults to `false`
* `boolean` **quoteURLs**  
   Should URLs always be quoted? If false they are only quoted when absolutely necessary. 
   Defaults to `false`
* `boolean` **writeNamespaceRules**  
   Should `@namespace` rules be written? 
   Defaults to `true`
* `boolean` **writeFontFaceRules**  
   Should `@font-face` rules be written? 
   Defaults to `true`
* `boolean` **writeKeyframesRules**  
   Should `@keyframes` rules be written? 
   Defaults to `true`
* `boolean` **writeMediaRules**  
   Should `@media` rules be written? 
   Defaults to `true`
* `boolean` **writePageRules**  
   Should `@page` rules be written? 
   Defaults to `true`
* `boolean` **writeViewportRules**  
   Should `@viewport` rules be written? 
   Defaults to `true`
* `boolean` **writeSupportsRules**  
   Should `@supports` rules be written? 
   Defaults to `true`
* `boolean` **writeUnknownRules**  
   Should unknown `@` rules be written? 
   Defaults to `true`
* `boolean` **forceCompress**  
   Should the CSS files be compressed, even if the timestamp of the compressed file is newer than the timestamp of the original CSS file? 
   Defaults to `false`
* `boolean` **verbose**  
   If `true` some more output is emitted. 
   Defaults to `false`
* `boolean` **browserCompliantMode** (since 1.4.0)
   If `true` the "browser compliant mode" for parsing is selected.
   Defaults to `false`.   
* `boolean` **keepDeprecatedProperties** (since 7.0.4)
   If `true`, deprecated properties like `*zoom` are kept when reading. If `false` they are discarded.
   Defaults to `false`.   
* `String` **sourceEncoding**  
   The encoding of the source CSS files to be used for reading the CSS file in case neither a `@charset` rule nor a BOM is present.
   Defaults to `ISO-8859-1` (was `UTF-8` before 7.0.4)
* `String` **targetFileExtension**  
   The filename extension that should be used for the minified/compressed CSS file. 
   Defaults to `.min.css`
* `String` **targetEncoding** (since 1.4.0)
   The encoding of the target CSS files to be used for writing the CSS file.
   Defaults to `UTF-8`.  

## News and noteworthy

v8.4.2 - work in progress
* Requires at least ph-commons 12.9.2
* Added the new class `CCssVersion` in `ph-css` with the constants `BUILD_VERSION` and `BUILD_TIMESTAMP`, read from the build-time generated `ph-css-version.properties`
* The forbidden-apis check now runs for all modules, with the `ph-forbidden-apis` signatures
* `CSSReader.readFromStream` passes an invalid `@charset` declaration to the parse exception callback instead of silently returning `null`
* Added the missing `@Immutable` / `@NotThreadSafe` annotations, and a `@deprecated` Javadoc tag naming the replacement to all deprecated elements
* `ph-csscompress-maven-plugin` declares its goal and parameters with the Maven plugin annotations instead of the legacy Javadoc tags.
  The parameter names and defaults are unchanged

v8.4.1 - 2026-11-14
* Updated to ph-commons 12.7.1 - including the BOM usage

v8.4.0 - 2026-11-03
* Optimised output only removes the unit from zero lengths, so e.g. `0%` in `hsl()` and `0s` in `transition` stay valid - see [issue #141](https://github.com/phax/ph-css/issues/141)
* `@supports` conditions support `selector()`, `font-tech()`, `font-format()`, `at-rule()`, `named-feature()` and `env()`, and keep unknown content as `<general-enclosed>` - see [issue #90](https://github.com/phax/ph-css/issues/90)
* Added the new classes `CSSSupportsConditionSelector`, `CSSSupportsConditionFunction`, `CSSSupportsConditionGeneralEnclosed` and `ECSSSupportsFunction`
* `:nth-child()`, `:nth-last-child()`, `:nth-of-type()` and `:nth-last-of-type()` are read as the new class `CSSSelectorMemberNth` (with the integers A and B) instead of `CSSSelectorSimpleMember` - see [issue #89](https://github.com/phax/ph-css/issues/89)
* Added support for the Selectors Level 4 syntax `:nth-child(An+B of S)`
* Selectors like `u+b` are no longer read as a unicode range, so `u+b .foo` can be parsed - see [issue #69](https://github.com/phax/ph-css/issues/69)
* Added support for the `@page :nth(An+B of <custom-ident>)` page selector of CSS GCPM 3 - see [issue #65](https://github.com/phax/ph-css/issues/65)
* All `toString ()` implementations use field names starting with an uppercase character

v8.3.0 - 2026-11-01
* `CCSSProperties.MAX_WIDTH` and `CCSSProperties.MAX_HEIGHT` accept the value `none`
* Aligned the value ranges of `CCSSProperties` with MDN: added missing keywords and unit-less numbers, and allowed the valid number of values for e.g. `display`, `overflow`, `background-position` and `background-size`
* Removed the values not valid according to MDN: `auto` from `padding*`, `hidden` from `outline-style`, `invert` from `outline-color`, percentages from `border-spacing`, and more than one value from the `outline-*` properties
* All properties accept the CSS-wide keywords `unset`, `revert` and `revert-layer`
* Added the new classes `CSSPropertyDoubleOrPercentage`, `CSSPropertyEnumOrNumberOrDouble`, `CSSPropertyList` and `CSSValueHelper`
* Added all standard and experimental properties documented on MDN to `ECSSProperty` and `CCSSProperties`, and the specifications they are defined in to `ECSSSpecification`
* `CCSSProperties` uses dedicated value ranges for all properties where the MDN syntax allows it, instead of `CSSPropertyFree`
* Renamed the misspelled `JUSITFY_CONTENT`, `JUSITFY_ITEMS` and `JUSITFY_SELF` of `ECSSProperty` and `CCSSProperties` to `JUSTIFY_*`.
  The old names stay as deprecated references and will be removed in the next major version
* Deprecated all entries of `ECSSProperty` and `CCSSProperties` that are not documented on MDN
* Property values accept `var()`, `env()` and `attr()`, numeric values accept math functions like `calc()`, and multiple values with parenthesis or quotes are split correctly
* `CSSColorHelper.isColorValue` accepts hex colours with alpha, the CSS Color Level 4 and 5 functions and the space separated syntax of `rgb()` and `hsl()`.
  Added `ECSSColor.REBECCAPURPLE` and the missing system colours to `ECSSColorName`
* Enumerated property values and units are matched case insensitively
* `background-image` and `list-style-image` accept image functions like `linear-gradient()`
* Added the classes `CSSPropertyUnsignedNumber`, `CSSPropertyUnsignedNumbers`, `CSSPropertyEnumOrUnsignedNumber`, `CSSPropertyEnumOrUnsignedNumbers`, `CSSPropertyEnumOrUnsignedNumberOrDouble` and `CSSPropertyUnsignedDouble`.
  They reject negative values for the properties where MDN does so
* Added the class `CSSPropertyEnumOrDouble`, and `font-weight` is limited to the range 1 to 1000
* Added the class `CSSPropertyEnumCombination`, that rejects repeated values and values that must stand alone, like `display: none none`
* `CSSColorHelper` and `CSSURLHelper` check the structure of the arguments of colour and image functions
* Added `CSSShortHandDescriptorFont`.
  The `font` shorthand handles `/ line-height` and comma separated families correctly, and includes `font-stretch`
* `CSSShortHandDescriptor` assigns optional values of a shorthand to a sub-property, up to its maximum argument count
* The default value of the sub-properties of the `padding` shorthand is `0` instead of the invalid `auto`
* Fixed the property name of `ECSSProperty.FLOOD_OPACITY` from `flood-opactiy` to `flood-opacity`

v8.2.3 - 2026-10-13
* Fixed `CSSParseHelper.unescapeURL` for hex escapes above U+10FFFF or in the surrogate range, and for a trailing backslash.
  See [#140](https://github.com/phax/ph-css/pull/140) - thx @Shaisolaris
* `CSSParseHelper.unescapeURL` now replaces the hex escape `\0` with U+FFFD as defined in CSS Syntax Level 3
* `CSSParseHelper.unescapeURL` now consumes a tab, newline (`\n`, `\r\n`, `\r`) or form feed after a hex escape, not only a space

v8.2.2 - 2026-09-29
* Added support for the range context of media queries (Media Queries Level 4) as in `@media (width >= 600px)`.
  See [#139](https://github.com/phax/ph-css/pull/139) - thx @shagkur
    * New enum `ECSSMediaRangeOperator` with the comparison operators `<`, `<=`, `>`, `>=` and `=`
    * `CSSMediaExpression` was extended with the left value, the left operator and the right operator - use `isRangeContext` to differentiate the range context from the classic `(feature: value)` form
    * Updated the CSS 3.0 grammar to support all range context forms, including `(value <op> feature <op> value)`
* Requires at least ph-commons 12.5.0

v8.2.1 - 2026-05-16
* Optimized output now compacts the box-model shorthand properties (`margin`, `padding`, `border-width`, `border-style`, `border-color`) so that e.g. `padding:10px 10px 10px 10px` is written as `padding:10px`.
  See [#126](https://github.com/phax/ph-css/issues/126) - thx @cjohansen
    * New extension point `CSSShortHandDescriptor.getOptimizedExpression` for descriptors that want to rewrite their expression on optimized write
    * Formatted (non-optimized) output is unchanged

v8.2.0 - 2026-04-27
* Updated to ph-commons 12.2.0
* Removed OSGI bundling
* Added support for CSS Nesting (CSS Nesting Module Level 1). See [#94](https://github.com/phax/ph-css/issues/94) and [#123](https://github.com/phax/ph-css/pull/123) - thx @blutorange
    * New interface `ICSSNestedRule` as a marker for all nested CSS elements
    * New interface `IHasCSSNestedRules` for managing nested rules
    * New class `CSSNestedDeclarations` to represent nested style declarations
    * Added support for relative selectors in nested style rules
    * Updated `CSSVisitor` and `ICSSVisitor` with `onBeginNestedDeclarations`/`onEndNestedDeclarations` callbacks
    * Updated the CSS 3.0 grammar to support nested rules and the nesting selector (`&`)
* Added support for the CSS `@property` rule. See [#121](https://github.com/phax/ph-css/issues/121) and [#122](https://github.com/phax/ph-css/pull/122) - thx @shagkur and @blutorange
    * New class `CSSPropertyRule` representing an `@property` at-rule with its descriptors
    * Invalid descriptors are silently dropped during parsing
* Allow bare identifiers as values inside `calc()`. This fixes parsing of CSS Color Module 5 relative-color syntax such as `oklch(from var(--c) 0.18 calc(c * 0.3) h)`. See [#125](https://github.com/phax/ph-css/issues/125) - thx @Artur-

v8.1.1 - 2025-12-09
* Added new CSS units `dvw` and `dvh`. See [#118](https://github.com/phax/ph-css/pull/118) - thx @shagkur
* Added new CSS units `dvmin`, `dvmax`, `svw`, `svh`, `svmin`, `svmax`, `lvw`, `lvh`, `lvmin`, `lvmax`

v8.1.0 - 2025-11-16
* Updated to ph-commons 12.1.0
* Using JSpecify annotations

v8.0.1 - 2025-10-28
* Add support for case sensitivity in attribute selector. See [#116](https://github.com/phax/ph-css/pull/116) - thx @Aditi-1400

v8.0.0 - 2025-08-25
* Requires Java 17 as the minimum version
* Updated to ph-commons 12.0.0
* Removed all deprecated methods marked for removal
* Removed the separation between CSS2 and CSS3 - all one now
* Removed class `ECSSVersion` and interface `ICSSVersionAware` because they have no real role anymore

v7.1.0 - 2025-08-20
* Improved the selector list handling in the grammar and added `@layer` support. See [#111](https://github.com/phax/ph-css/pull/111) - thx @shagkur and @jmini
    * This also fixes the issue #110  

v7.0.5 - 2025-08-19
* Extended the enum `ECSSUnit` with additional new units
* Changed the parser to accept any kind of dimension. See [#114](https://github.com/phax/ph-css/issues/114) - thx @shapiroronny
    * This was basically necessary, because the internal parse method created would exceed 64KB :-/

v7.0.4 - 2025-02-17
* Added additional media query features. See [#104](https://github.com/phax/ph-css/pull/104) - thx @nhubbard
* Added new setting `CSSReaderSettings.setKeepDeprecatedProperties(boolean)` to customize if they should be read or discarded. See [#107](https://github.com/phax/ph-css/issues/107) - thx @hrozhkov1
* Added the property `keepDeprecatedProperties` to the Maven plugin
* Changed the default reading charset of the Maven plugin from `UTF-8` to `ISO-8859-1` to comply to the API based reading
* Added the `targetDirectory` property to the Maven plugin. See [#106](https://github.com/phax/ph-css/issues/106) - thx @isochronous

v7.0.3 - 2024-09-23
* Added support for the `:is`, `:has` and `:where` pseudo functions, fixing [#88](https://github.com/phax/ph-css/issues/88) (thx @brbog), [#97](https://github.com/phax/ph-css/issues/97) (thx @nafg) and [#101](https://github.com/phax/ph-css/issues/101) (thx @subbudvk) 

v7.0.2 - 2024-03-28
* Updated to ph-commons 11.1.5
* Created Java 21 compatibility

v7.0.1 - 2023-07-31
* Updated to ph-commons 11.1

v7.0.0 - 2023-02-01
* Using Java 11 as the baseline
* Updated to ph-commons 11

v6.5.0 - 2022-01-28
* Re-added explicit support for deprecated property names starting with `$` or `*` but only inside style declarations. See [issue #84](https://github.com/phax/ph-css/issues/84) and [PR #85](https://github.com/phax/ph-css/pull/85) - thanks @shagkur
* Therefore `ICSSParseErrorHandler.onCSSDeprecatedProperty` was added

v6.4.4 - 2022-01-18
* Added support for `:host-context`. See [issue #80](https://github.com/phax/ph-css/issues/80) and [PR #81](https://github.com/phax/ph-css/pull/81) - thanks @shagkur
* Improved support for the scientific number parsing. See [issue #82](https://github.com/phax/ph-css/issues/82) and [PR #83](https://github.com/phax/ph-css/pull/83) - thanks @shagkur

v6.4.3 - 2022-01-13
* Extended API of `CSSReaderDeclarationList`. See [issue #78](https://github.com/phax/ph-css/issues/78) - thanks @shagkur
* Added support for the scientific number (as in `1e6`) support in parsing. See [issue #79](https://github.com/phax/ph-css/issues/79) - thanks @shagkur

v6.4.2 - 2022-01-12
* Improved support for `:host` and `::slotted`. See [issue #77](https://github.com/phax/ph-css/issues/77) - thanks @shagkur
* Added a possibility to differentiate between String and Identifier in `CSSExpressionMemberTermSimple`. See [issue #75](https://github.com/phax/ph-css/issues/75) and [PR #76](https://github.com/phax/ph-css/pull/76) - thanks @shagkur

v6.4.1 - 2022-01-10
* Added support for `:host` and `::slotted`. See [issue #73](https://github.com/phax/ph-css/issues/73) and [PR #74](https://github.com/phax/ph-css/pull/74) - thanks @shagkur
* Renamed the "math*" rules to "calc*" - that also touched a few internal constants
* Fixed the emitting of pseudo selector functions without parameters (as in `:lang()`). See [issue #72](https://github.com/phax/ph-css/issues/72)) - thanks @shagkur
* Updated to latest version of ParserGeneratorCC for a bit more efficient code

v6.4.0 - 2021-11-22
* Fixed SonarCloud issues
* Removed the serialisability of the objects, because it was never done in a consistent way
* Added support for the `flex` shorthand property 

v6.3.4 - 2021-06-09
* Fixed an error with the shorthand expansion of `border-width`. See [PR #68](https://github.com/phax/ph-css/pull/68) - thanks @rockwotj

v6.3.3 - 2021-05-31
* Allow unknown rules inside `@media` rules. See [issue #67](https://github.com/phax/ph-css/issues/67) - thanks @yinkwok-ys

v6.3.2 - 2021-05-25
* Fixed an error with the negation parameters. See [issue #66](https://github.com/phax/ph-css/issues/66) - thanks @rockwotj

v6.3.1 - 2021-05-02
* Added support for `@footnote` in `@page` rules. See [PR #64](https://github.com/phax/ph-css/pull/64) - thanks @schmidti159

v6.3.0 - 2021-03-22
* Updated to ph-commons 10

v6.2.4 - 2021-02-25
* Updated to ph-commons 9.4.6, leading to a more resilient DataURL parsing
* Fixed the ignorance of minimum and maximum parameter count in class `CSSPropertyColors`
* Fixed the case-sensitivity of CSS variables declarations. See [issue #63](https://github.com/phax/ph-css/issues/63)

v6.2.3 - 2020-05-14
* Fixed an issue with the URL visitor not recursively descending into expression members. See [issue #59](https://github.com/phax/ph-css/issues/59)

v6.2.2 - 2020-03-29
* Updated to ph-commons 9.4.0

v6.2.1 - 2020-02-29
* Improved the pattern for colors in hex values. See [PR #55](https://github.com/phax/ph-css/pull/55).
* Fixed a grammar issue that resulted in failed `calc` parsing ([issue #57](https://github.com/phax/ph-css/pull/57)). The implications of this change are, that the special IE6 and IE7 hacks with `$` and `*` as identifier prefixes are no longer supported. If you need to parse CSS suitable for these old browsers, stay with v6.2.0. 
* Updated CSS properties of the completed specifications

v6.2.0 - 2019-06-30
* Fixed NPE in `CSSWriterSettings.DEFAULT_SETTINGS` because of wrong initialization order (#53)
* Added some `-o-` media expression features
* Changing browser compliant parsing in a way, so that less `null` is returned in parsing (#41)
* The default "custom error handler" for parsing was changed from `ThrowingCSSParseErrorHandler` to `LoggingCSSParseErrorHandler` for best browser compliant mode handling
* Improved fault tolerance in parsing when "browser compliant mode" is enabled

v6.1.3 - 2019-06-12
* Added some performance tweaks
* Added possibility to disable the usage of the source location using `CSSReaderSettings` (for performance reasons)

v6.1.2 - 2019-02-17
* Extended list of known media expression features (e.g. used in Bootstrap 4)

v6.1.1 - 2018-04-11
* Allow nested `calc` function (#48)

v6.1.0 - 2018-03-23
* Fixed a grammar issue for `calc` with spaces (as in `width: calc( 100% - 2.4em );`)
* Removed dependency upon `java.awt.Color` for improved Android compatibility.

v6.0.0 - 2017-12-20
* Extracted base class `AbstractHasTopLevelRules` for type-safe access of top-level rules (#39)
* Updated to ph-commons 9.0.0
* Extended API to more easily access the CSS declaration expression string (#43)
* Data URI scheme is treated case-insensitive (#44)
* Extended API for easier CSS property comparison (#45)

v5.0.4 - 2017-04-06
* Improved special identifier handling in expressions (#38)
* Added support for css-grid spec with new "line-name" syntax element
* Added new CSS units: `fr`, `vmax` and `Q`

v5.0.3 - 2017-01-09
* Binds to ph-commons 8.6.0
* Added custom callback for illegal characters

v5.0.2 - 2016-10-21
* Made tab size configurable (issue #29)
* Improved media expressions (issue #30)
* Allowing to disable consistency checks in class `CSSValue`
* Made CSS interpretation warnings customizable with class `ICSSInterpretErrorHandler` (issue #33)

v5.0.1 - 2016-08-17
* Using "modern java template" for JavaCC parser - results in quicker execution
* Enhancement issue #27
* Integrated `ph-csscompress-maven-plugin` into this repository
* Bug fix wrong OutputStream (issue #28) 

v5.0.0 - 2016-06-12
* Using JDK8 as the basis
* removed explicit grammar for CSS 2.1 (issue #20)
* Added browser compliant error handler

v4.2.0 - 2018-03-22
* Removed dependency upon `java.awt.Color` for improved Android compatibility.

v4.1.6 - 2016-10-21
* Made CSS interpretation warnings customizable with class `ICSSInterpretErrorHandler` (issue #33)

v4.1.5 - 2016-09-16
* Improved media expressions (issue #30)
* Integrated ph-csscompress-maven-plugin into this project (compatibility to 5.x)

v4.1.4
* Improved browser compliant parsing (issue #26)

v4.1.3
* Improved browser compliant parsing (issue #24)

v4.1.2
* Improved browser compliant parsing (issue #21)

v4.1.1
* Skipping style rules with invalid selectors in browser compliant mode
* allowing `--` identifier prefix
* improved unknown rule parsing (issues #17, #18, #19)

v4.1.0
* Improved calc parsing
* extended support for page rules with page margin blocks

v4.0.1
* Added customizable newline characters

v4.0.0
* Updated to ph-commons 6.0.0
* Added "browser compliant parsing mode"

v3.9.2
* Updated to ph-commons 5.7.1 
* fix for some minor issues

v3.9.1
* Updated to ph-commons 5.6.0
* fix for some shorthand handling

v3.9.0
* API improvements and support for vendor specific `-calc` added

v3.8.2
* small bugfix release

v3.8.1
* improvements for expression parsing and single line comment handling 

v3.8.0
* initial version in `com.helger` group and package 

---

My personal [Coding Styleguide](https://github.com/phax/meta/blob/master/CodingStyleguide.md) |
It is appreciated if you star the GitHub project if you like it.
