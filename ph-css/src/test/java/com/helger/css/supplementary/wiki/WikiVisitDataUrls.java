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
package com.helger.css.supplementary.wiki;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.css.decl.CSSDeclaration;
import com.helger.css.decl.CSSExpressionMemberTermURI;
import com.helger.css.decl.CSSImportRule;
import com.helger.css.decl.CSSURI;
import com.helger.css.decl.CascadingStyleSheet;
import com.helger.css.decl.ICSSTopLevelRule;
import com.helger.css.decl.visit.CSSVisitor;
import com.helger.css.decl.visit.DefaultCSSUrlVisitor;
import com.helger.css.reader.CSSReader;
import com.helger.css.utils.CSSDataURL;

/**
 * Example how to extract all URLs from a certain CSS file using a {@link DefaultCSSUrlVisitor} and
 * handle them as data URLs.
 *
 * @author Philip Helger
 */
public final class WikiVisitDataUrls
{
  private static final Logger LOGGER = LoggerFactory.getLogger (WikiVisitDataUrls.class);

  public void readFromStyleAttributeWithAPI ()
  {
    final String sStyle = "@import '/folder/foobar.css';\n" +
                          "div{background:fixed url(data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAoAAAAKCAIAAAACUFjqAAAABGdBTUEAALGPC/xhBQAAAAlwSFlzAAALEgAACxIB0t1+/AAAAAd0SU1FB9EFBAoYMhVvMQIAAAAtSURBVHicY/z//z8DHoBH+v///yy4FDEyMjIwMDDhM3lgpaEuh7gTEzDiDxYA9HEPDF90e5YAAAAASUVORK5CYII=) !important;}\n" +
                          "span { background-image:url('/my/folder/b.gif');}";
    final CascadingStyleSheet aCSS = CSSReader.readFromString (sStyle);
    CSSVisitor.visitCSSUrl (aCSS, new DefaultCSSUrlVisitor ()
    {
      // Called for each import
      @Override
      public void onImport (@NonNull final CSSImportRule aImportRule)
      {
        LOGGER.info ("Import: " + aImportRule.getLocationString ());
      }

      // Call for URLs outside of URLs
      @Override
      public void onUrlDeclaration (@Nullable final ICSSTopLevelRule aTopLevelRule,
                                    @NonNull final CSSDeclaration aDeclaration,
                                    @NonNull final CSSExpressionMemberTermURI aURITerm)
      {
        final CSSURI aURI = aURITerm.getURI ();

        if (aURI.isDataURL ())
        {
          final CSSDataURL aDataURL = aURI.getAsDataURL ();
          LOGGER.info (aDeclaration.getProperty () +
                       " - references data URL with " +
                       aDataURL.getContentLength () +
                       " bytes of content");
        }
        else
          LOGGER.info (aDeclaration.getProperty () + " - references regular URL: " + aURI.getURI ());
      }
    });
  }
}
