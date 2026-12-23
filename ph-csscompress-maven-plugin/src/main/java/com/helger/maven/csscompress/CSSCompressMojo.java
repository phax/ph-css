/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.maven.csscompress;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.function.Function;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.charset.CharsetHelper;
import com.helger.base.io.EAppend;
import com.helger.base.system.ENewLineMode;
import com.helger.base.system.EOperatingSystem;
import com.helger.css.CCSS;
import com.helger.css.CSSFilenameHelper;
import com.helger.css.decl.CascadingStyleSheet;
import com.helger.css.handler.ICSSParseExceptionCallback;
import com.helger.css.reader.CSSReader;
import com.helger.css.reader.CSSReaderSettings;
import com.helger.css.writer.CSSWriter;
import com.helger.css.writer.CSSWriterSettings;
import com.helger.io.file.FileHelper;
import com.helger.io.file.FileOperationManager;
import com.helger.io.file.FilenameHelper;
import com.helger.io.resource.FileSystemResource;

/**
 * Compress existing CSS file using ph-css compressor.
 */
@NotThreadSafe
@Mojo (name = "csscompress", defaultPhase = LifecyclePhase.GENERATE_RESOURCES)
public final class CSSCompressMojo extends AbstractMojo
{
  private static final String [] EXTENSIONS_CSS_COMPRESSED = { CCSS.FILE_EXTENSION_MIN_CSS,
                                                               "-min.css",
                                                               ".minified.css",
                                                               "-minified.css" };

  /**
   * The Maven Project.
   */
  @Parameter (defaultValue = "${project}", readonly = true, required = true)
  private MavenProject m_aProject;

  /**
   * The directory where the source CSS files reside. It must be an existing directory.
   */
  @Parameter (name = "sourceDirectory", property = "sourceDirectory", defaultValue = "${basedir}/src/main/resources", required = true)
  private File m_aSourceDirectory;

  /**
   * The directory where the target CSS files reside. If the directory is not existing, it is
   * created. If no target directory is provided, the source directory will be used.
   */
  @Parameter (name = "targetDirectory", property = "targetDirectory")
  private File m_aTargetDirectory;

  /**
   * Should all directories be scanned recursively for CSS files to compress?
   */
  @Parameter (name = "recursive", property = "recursive", defaultValue = "true")
  private boolean m_bRecursive = true;

  /**
   * Should unnecessary code be removed (e.g. rules without declarations)?
   */
  @Parameter (name = "removeUnnecessaryCode", property = "removeUnnecessaryCode", defaultValue = "false")
  private boolean m_bRemoveUnnecessaryCode = false;

  /**
   * Should URLs always be quoted? If false they are only quoted when absolutely necessary.
   */
  @Parameter (name = "quoteURLs", property = "quoteURLs", defaultValue = "false")
  private boolean m_bQuoteURLs = false;

  /**
   * Should <code>@namespace</code> rules be written?
   *
   * @since 1.0.18
   */
  @Parameter (name = "writeNamespaceRules", property = "writeNamespaceRules", defaultValue = "true")
  private boolean m_bWriteNamespaceRules = true;

  /**
   * Should <code>@font-face</code> rules be written?
   */
  @Parameter (name = "writeFontFaceRules", property = "writeFontFaceRules", defaultValue = "true")
  private boolean m_bWriteFontFaceRules = true;

  /**
   * Should <code>@keyframes</code> rules be written?
   */
  @Parameter (name = "writeKeyframesRules", property = "writeKeyframesRules", defaultValue = "true")
  private boolean m_bWriteKeyframesRules = true;

  /**
   * Should <code>@media</code> rules be written?
   */
  @Parameter (name = "writeMediaRules", property = "writeMediaRules", defaultValue = "true")
  private boolean m_bWriteMediaRules = true;

  /**
   * Should <code>@page</code> rules be written?
   */
  @Parameter (name = "writePageRules", property = "writePageRules", defaultValue = "true")
  private boolean m_bWritePageRules = true;

  /**
   * Should <code>@viewport</code> rules be written?
   *
   * @since 1.0.18
   */
  @Parameter (name = "writeViewportRules", property = "writeViewportRules", defaultValue = "true")
  private boolean m_bWriteViewportRules = true;

  /**
   * Should <code>@supports</code> rules be written?
   *
   * @since 1.0.18
   */
  @Parameter (name = "writeSupportsRules", property = "writeSupportsRules", defaultValue = "true")
  private boolean m_bWriteSupportsRules = true;

  /**
   * Should unknown <code>@</code> rules be written?
   *
   * @since 1.1.0
   */
  @Parameter (name = "writeUnknownRules", property = "writeUnknownRules", defaultValue = "true")
  private boolean m_bWriteUnknownRules = true;

  /**
   * Should the CSS files be compressed, even if the timestamp of the compressed file is newer than
   * the timestamp of the original CSS file?
   */
  @Parameter (name = "forceCompress", property = "forceCompress", defaultValue = "false")
  private boolean m_bForceCompress = false;

  /**
   * If true some more output is emitted.
   */
  @Parameter (name = "verbose", property = "verbose", defaultValue = "false")
  private boolean m_bVerbose = false;

  /**
   * If true the "browser compliant mode" for parsing is selected.
   *
   * @since 1.4.0
   */
  @Parameter (name = "browserCompliantMode", property = "browserCompliantMode", defaultValue = "false")
  private boolean m_bBrowserCompliantMode = CSSReaderSettings.DEFAULT_BROWSER_COMPLIANT_MODE;

  /**
   * If true the deprecated properties should be kept when reading, otherwise they are discarded.
   *
   * @since 7.0.4
   */
  @Parameter (name = "keepDeprecatedProperties", property = "keepDeprecatedProperties", defaultValue = "false")
  private boolean m_bKeepDeprecatedProperties = CSSReaderSettings.DEFAULT_KEEP_DEPRECATED_PROPERTIES;

  /**
   * The encoding of the source CSS files to be used for reading the CSS file in case neither
   * a @charset rule nor a BOM is present.
   */
  @Parameter (name = "sourceEncoding", property = "sourceEncoding", defaultValue = "ISO-8859-1")
  private String m_sSourceEncoding = CSSReaderSettings.DEFAULT_CHARSET.name ();

  /**
   * The filename extension that should be used for the minified/compressed CSS file.
   */
  @Parameter (name = "targetFileExtension", property = "targetFileExtension", defaultValue = ".min.css")
  private String m_sTargetFileExtension = CCSS.FILE_EXTENSION_MIN_CSS;

  /**
   * The encoding of the target CSS files to be used for writing the CSS file.
   *
   * @since 1.4.0
   */
  @Parameter (name = "targetEncoding", property = "targetEncoding", defaultValue = "UTF-8")
  private String m_sTargetEncoding = StandardCharsets.UTF_8.name ();

  /**
   * The new line mode to be used for writing the files. Valid values are <code>win</code> to use
   * "\r\n", <code>unix</code> to use "\n", <code>mac</code> to use "\r" or <code>system</code> to
   * use the system default line ending. By default the Unix new line mode is used for backwards
   * compatibility.
   *
   * @since 1.5.1
   */
  @Parameter (name = "newLineMode", property = "newLineMode")
  private ENewLineMode m_eNewLineMode = CSSWriterSettings.DEFAULT_NEW_LINE_MODE;

  public void setSourceDirectory (final File aDir) throws IOException
  {
    m_aSourceDirectory = aDir;
    if (!m_aSourceDirectory.isAbsolute ())
      m_aSourceDirectory = new File (m_aProject.getBasedir (), aDir.getPath ()).getCanonicalFile ();
    if (!m_aSourceDirectory.exists ())
      getLog ().error ("CSS source directory '" + m_aSourceDirectory + "' does not exist!");
  }

  public void setTargetDirectory (final File aDir) throws IOException
  {
    m_aTargetDirectory = aDir;
    if (!m_aTargetDirectory.isAbsolute ())
      m_aTargetDirectory = new File (m_aProject.getBasedir (), aDir.getPath ()).getCanonicalFile ();
    // The creation happens below, if the prerequisites are fulfilled
  }

  public void setRecursive (final boolean bRecursive)
  {
    m_bRecursive = bRecursive;
  }

  public void setRemoveUnnecessaryCode (final boolean bRemoveUnnecessaryCode)
  {
    m_bRemoveUnnecessaryCode = bRemoveUnnecessaryCode;
  }

  public void setQuoteURLs (final boolean bQuoteURLs)
  {
    m_bQuoteURLs = bQuoteURLs;
  }

  public void setWriteNamespaceRules (final boolean bWriteNamespaceRules)
  {
    m_bWriteNamespaceRules = bWriteNamespaceRules;
  }

  public void setWriteFontFaceRules (final boolean bWriteFontFaceRules)
  {
    m_bWriteFontFaceRules = bWriteFontFaceRules;
  }

  public void setWriteKeyframesRules (final boolean bWriteKeyframesRules)
  {
    m_bWriteKeyframesRules = bWriteKeyframesRules;
  }

  public void setWriteMediaRules (final boolean bWriteMediaRules)
  {
    m_bWriteMediaRules = bWriteMediaRules;
  }

  public void setWritePageRules (final boolean bWritePageRules)
  {
    m_bWritePageRules = bWritePageRules;
  }

  public void setWriteViewportRules (final boolean bWriteViewportRules)
  {
    m_bWriteViewportRules = bWriteViewportRules;
  }

  public void setWriteSupportsRules (final boolean bWriteSupportsRules)
  {
    m_bWriteSupportsRules = bWriteSupportsRules;
  }

  public void setWriteUnknownRules (final boolean bWriteUnknownRules)
  {
    m_bWriteUnknownRules = bWriteUnknownRules;
  }

  public void setForceCompress (final boolean bForceCompress)
  {
    m_bForceCompress = bForceCompress;
  }

  public void setVerbose (final boolean bVerbose)
  {
    m_bVerbose = bVerbose;
  }

  public void setBrowserCompliantMode (final boolean bBrowserCompliantMode)
  {
    m_bBrowserCompliantMode = bBrowserCompliantMode;
  }

  public void setKeepDeprecatedProperties (final boolean bKeepDeprecatedProperties)
  {
    m_bKeepDeprecatedProperties = bKeepDeprecatedProperties;
  }

  public void setSourceEncoding (final String sSourceEncoding)
  {
    // Throws an exception on an illegal charset
    CharsetHelper.getCharsetFromName (sSourceEncoding);
    m_sSourceEncoding = sSourceEncoding;
  }

  public void setTargetFileExtension (final String sTargetFileExtension)
  {
    m_sTargetFileExtension = sTargetFileExtension;
  }

  public void setTargetEncoding (final String sTargetEncoding)
  {
    // Throws an exception on an illegal charset
    CharsetHelper.getCharsetFromName (sTargetEncoding);
    m_sTargetEncoding = sTargetEncoding;
  }

  public void setNewLineMode (final String sNewLineMode)
  {
    if ("win".equalsIgnoreCase (sNewLineMode) || "windows".equalsIgnoreCase (sNewLineMode))
      m_eNewLineMode = ENewLineMode.WINDOWS;
    else
      if ("linux".equalsIgnoreCase (sNewLineMode) || "unix".equalsIgnoreCase (sNewLineMode))
        m_eNewLineMode = ENewLineMode.UNIX;
      else
        if ("mac".equalsIgnoreCase (sNewLineMode) || "apple".equalsIgnoreCase (sNewLineMode))
          m_eNewLineMode = ENewLineMode.MAC;
        else
          if ("system".equalsIgnoreCase (sNewLineMode))
            m_eNewLineMode = ENewLineMode.DEFAULT;
  }

  /**
   * Check if the passed file is already compressed. The check is only done using the file extension
   * of the file name.
   *
   * @param sFilename
   *        The filename to be checked.
   * @return <code>true</code> if the file is already compressed.
   */
  private static boolean _isAlreadyCompressed (final String sFilename)
  {
    for (final String sExt : EXTENSIONS_CSS_COMPRESSED)
      if (sFilename.endsWith (sExt))
        return true;
    return false;
  }

  @NonNull
  private String _getSourceRelativePath (@NonNull final File aFile)
  {
    return aFile.getAbsolutePath ().substring (m_aSourceDirectory.getAbsolutePath ().length () + 1);
  }

  private void _compressCSSFile (@NonNull final File aSourceFile)
  {
    final String sSourceRelativePath = _getSourceRelativePath (aSourceFile);

    // Compress the file only if the compressed file is older than the original
    // file. Note: lastModified on a non-existing file returns 0L
    final boolean bTargetDirEqualsSourceDir = m_aTargetDirectory == null ||
                                              m_aTargetDirectory.getAbsolutePath ()
                                                             .equals (m_aSourceDirectory.getAbsolutePath ());
    final File aCompressedFile;
    {
      if (bTargetDirEqualsSourceDir)
      {
        // Use the custom extension
        aCompressedFile = new File (FilenameHelper.getWithoutExtension (aSourceFile.getAbsolutePath ()) +
                                    m_sTargetFileExtension);
      }
      else
      {
        // Source and target are different
        aCompressedFile = new File (m_aTargetDirectory,
                                    FilenameHelper.getWithoutExtension (sSourceRelativePath) + m_sTargetFileExtension);
      }
    }

    if (aCompressedFile.lastModified () < aSourceFile.lastModified () || m_bForceCompress)
    {
      if (m_bVerbose)
        getLog ().info ("Start compressing CSS file " + sSourceRelativePath);
      else
        getLog ().debug ("Start compressing CSS file " + sSourceRelativePath);

      final ICSSParseExceptionCallback aExHdl = ex -> getLog ().error ("Failed to parse CSS file " +
                                                                       sSourceRelativePath,
                                                                       ex);
      final Charset aFallbackCharset = CharsetHelper.getCharsetFromName (m_sSourceEncoding);
      final CSSReaderSettings aSettings = new CSSReaderSettings ().setFallbackCharset (aFallbackCharset)
                                                                  .setCustomExceptionHandler (aExHdl)
                                                                  .setBrowserCompliantMode (m_bBrowserCompliantMode)
                                                                  .setKeepDeprecatedProperties (m_bKeepDeprecatedProperties);
      final CascadingStyleSheet aCSS = CSSReader.readFromFile (aSourceFile, aSettings);
      if (aCSS != null)
      {
        // We read it!
        final FileSystemResource aDestFile = new FileSystemResource (aCompressedFile);
        try
        {
          final CSSWriterSettings aWriterSettings = new CSSWriterSettings ();
          aWriterSettings.setOptimizedOutput (true);
          aWriterSettings.setRemoveUnnecessaryCode (m_bRemoveUnnecessaryCode);
          aWriterSettings.setNewLineMode (m_eNewLineMode);
          aWriterSettings.setQuoteURLs (m_bQuoteURLs);
          aWriterSettings.setWriteNamespaceRules (m_bWriteNamespaceRules);
          aWriterSettings.setWriteFontFaceRules (m_bWriteFontFaceRules);
          aWriterSettings.setWriteKeyframesRules (m_bWriteKeyframesRules);
          aWriterSettings.setWriteMediaRules (m_bWriteMediaRules);
          aWriterSettings.setWritePageRules (m_bWritePageRules);
          aWriterSettings.setWriteViewportRules (m_bWriteViewportRules);
          aWriterSettings.setWriteSupportsRules (m_bWriteSupportsRules);
          aWriterSettings.setWriteUnknownRules (m_bWriteUnknownRules);

          final Charset aTargetCharset = CharsetHelper.getCharsetFromName (m_sTargetEncoding);
          new CSSWriter (aWriterSettings).writeCSS (aCSS, aDestFile.getWriter (aTargetCharset, EAppend.TRUNCATE));
        }
        catch (final IOException ex)
        {
          getLog ().error ("Failed to write compressed CSS file '" + aCompressedFile.toString () + "' to disk", ex);
        }
      }
    }
    else
    {
      if (m_bVerbose)
        getLog ().info ("Ignoring already compressed CSS file " + sSourceRelativePath);
      else
        getLog ().debug ("Ignoring already compressed CSS file " + sSourceRelativePath);
    }
  }

  private void _scanDirectory (@NonNull final File aDir)
  {
    for (final File aChild : FileHelper.getDirectoryContent (aDir))
    {
      if (aChild.isDirectory ())
      {
        // Shall we recurse into sub-directories?
        if (m_bRecursive)
          _scanDirectory (aChild);
      }
      else
        if (aChild.isFile () &&
            CSSFilenameHelper.isCSSFilename (aChild.getName ()) &&
            !_isAlreadyCompressed (aChild.getName ()))
        {
          // We're ready to rumble!
          _compressCSSFile (aChild);
        }
    }
  }

  public void execute () throws MojoExecutionException
  {
    if (m_bVerbose)
      getLog ().info ("Start compressing CSS files in directory " + m_aSourceDirectory.getPath ());

    // Consistency check
    if (m_aTargetDirectory != null)
    {
      // Case insensitive comparison on Windows
      final boolean bCaseInsensitiveOS = EOperatingSystem.getCurrentOS ().isWindowsBased ();
      final Function <File, String> fGetPath = bCaseInsensitiveOS ? f -> f.getAbsolutePath ().toLowerCase (Locale.ROOT)
                                                                  : File::getAbsolutePath;

      if (m_bRecursive && fGetPath.apply (m_aTargetDirectory).startsWith (fGetPath.apply (m_aSourceDirectory)))
      {
        throw new IllegalStateException ("Target directory MUST NOT be a child of the source directory in recursive mode");
      }

      // Make sure, target directory exists
      if (!m_aTargetDirectory.exists ())
      {
        getLog ().info ("CSS target directory '" + m_aTargetDirectory + "' does not exist and will be created!");
        FileOperationManager.INSTANCE.createDirRecursive (m_aTargetDirectory);
      }
    }

    _scanDirectory (m_aSourceDirectory);
  }
}
