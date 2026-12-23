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

import com.helger.css.CSSSourceLocation;
import com.helger.css.decl.CSSDeclaration;
import com.helger.css.decl.CSSExpressionMemberTermURI;
import com.helger.css.decl.CSSImportRule;
import com.helger.css.decl.CascadingStyleSheet;
import com.helger.css.decl.ICSSTopLevelRule;
import com.helger.css.decl.visit.CSSVisitor;
import com.helger.css.decl.visit.DefaultCSSUrlVisitor;
import com.helger.css.reader.CSSReader;

/**
 * Example how to extract all URLs from a certain CSS file using a {@link DefaultCSSUrlVisitor}.
 *
 * @author Philip Helger
 */
public final class WikiVisitUrls
{
  private static final Logger LOGGER = LoggerFactory.getLogger (WikiVisitUrls.class);

  public static String getSourceLocationString (@NonNull final CSSSourceLocation aSourceLoc)
  {
    return "source location reaches from [" +
           aSourceLoc.getFirstTokenBeginLineNumber () +
           "/" +
           aSourceLoc.getFirstTokenBeginColumnNumber () +
           "] up to [" +
           aSourceLoc.getLastTokenEndLineNumber () +
           "/" +
           aSourceLoc.getLastTokenEndColumnNumber () +
           "]";
  }

  public void readFromStyleAttributeWithAPI ()
  {
    final String sStyle = "@import 'foobar.css';\n" +
                          "div{background:fixed url(a.gif) !important;}\n" +
                          "span { background-image:url('/my/folder/b.gif');}";
    final CascadingStyleSheet aCSS = CSSReader.readFromString (sStyle);
    CSSVisitor.visitCSSUrl (aCSS, new DefaultCSSUrlVisitor ()
    {
      // Called for each import
      @Override
      public void onImport (@NonNull final CSSImportRule aImportRule)
      {
        LOGGER.info ("Import: " +
                     aImportRule.getLocationString () +
                     " - " +
                     getSourceLocationString (aImportRule.getSourceLocation ()));
      }

      // Call for URLs outside of URLs
      @Override
      public void onUrlDeclaration (@Nullable final ICSSTopLevelRule aTopLevelRule,
                                    @NonNull final CSSDeclaration aDeclaration,
                                    @NonNull final CSSExpressionMemberTermURI aURITerm)
      {
        LOGGER.info (aDeclaration.getProperty () +
                     " - references: " +
                     aURITerm.getURIString () +
                     " - " +
                     getSourceLocationString (aURITerm.getSourceLocation ()));
      }
    });
  }
}
