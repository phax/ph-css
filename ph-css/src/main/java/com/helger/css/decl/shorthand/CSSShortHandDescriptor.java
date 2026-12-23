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
package com.helger.css.decl.shorthand;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.Nonempty;
import com.helger.annotation.style.OverrideOnDemand;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.css.ICSSWriterSettings;
import com.helger.css.decl.CSSDeclaration;
import com.helger.css.decl.CSSExpression;
import com.helger.css.decl.CSSExpressionMemberTermSimple;
import com.helger.css.decl.ICSSExpressionMember;
import com.helger.css.property.CSSPropertyFree;
import com.helger.css.property.ECSSProperty;
import com.helger.css.property.ICSSProperty;
import com.helger.css.writer.CSSWriterSettings;

/**
 * A single descriptor for a short hand property (like font or border)
 *
 * @author Philip Helger
 * @since 3.7.4
 */
@Immutable
public class CSSShortHandDescriptor
{
  private final ECSSProperty m_eProperty;
  private final ICommonsList <CSSPropertyWithDefaultValue> m_aSubProperties;

  public CSSShortHandDescriptor (@NonNull final ECSSProperty eProperty,
                                 @NonNull @Nonempty final CSSPropertyWithDefaultValue... aSubProperties)
  {
    ValueEnforcer.notNull (eProperty, "Property");
    ValueEnforcer.notEmptyNoNullValue (aSubProperties, "SubProperties");
    m_eProperty = eProperty;
    m_aSubProperties = new CommonsArrayList <> (aSubProperties);

    // Check that a free text property may only be at the end
    final int nMax = aSubProperties.length;
    for (int i = 0; i < nMax; ++i)
    {
      final CSSPropertyWithDefaultValue aSubProperty = aSubProperties[i];
      final ICSSProperty aProp = aSubProperty.getProperty ();
      if (aProp instanceof CSSPropertyFree && i < nMax - 1)
        throw new IllegalArgumentException ("The SubProperty " +
                                            aSubProperty +
                                            " may not use an unspecified CSSPropertyFree except for the last element!");
    }
  }

  @NonNull
  public ECSSProperty getProperty ()
  {
    return m_eProperty;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <CSSPropertyWithDefaultValue> getAllSubProperties ()
  {
    return m_aSubProperties.getClone ();
  }

  /**
   * Modify the passed expression members before they are splitted
   *
   * @param aExpressionMembers
   *        The list to be modified. Never <code>null</code> but maybe empty.
   */
  @OverrideOnDemand
  protected void modifyExpressionMembers (@NonNull final ICommonsList <ICSSExpressionMember> aExpressionMembers)
  {}

  /**
   * Return an optimized version of the passed expression suitable for writing in optimized output
   * mode. The default implementation returns the input unchanged. Sub-classes may override this to
   * collapse redundant values (e.g. <code>10px 10px 10px 10px</code> &rarr; <code>10px</code> for
   * margin and padding).
   *
   * @param aExpression
   *        The original expression of the declaration. Never <code>null</code>.
   * @param aSettings
   *        The writer settings used to render the output. Never <code>null</code>.
   * @return The expression to be rendered. Never <code>null</code>. May be the same instance as
   *         <code>aExpression</code> when no optimization is applicable.
   * @since 8.2.1
   */
  @NonNull
  @OverrideOnDemand
  public CSSExpression getOptimizedExpression (@NonNull final CSSExpression aExpression,
                                               @NonNull final ICSSWriterSettings aSettings)
  {
    return aExpression;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <CSSDeclaration> getSplitIntoPieces (@NonNull final CSSDeclaration aDeclaration)
  {
    ValueEnforcer.notNull (aDeclaration, "Declaration");

    // Check that declaration matches this property
    if (!aDeclaration.hasProperty (m_eProperty))
      throw new IllegalArgumentException ("Cannot split a '" +
                                          aDeclaration.getProperty () +
                                          "' as a '" +
                                          m_eProperty.getName () +
                                          "'");

    // global
    final int nSubProperties = m_aSubProperties.size ();
    final ICommonsList <CSSDeclaration> ret = new CommonsArrayList <> ();
    final ICommonsList <ICSSExpressionMember> aExpressionMembers = aDeclaration.getExpression ().getAllMembers ();

    // Modification for margin and padding and others
    modifyExpressionMembers (aExpressionMembers);

    final int nExpressionMembers = aExpressionMembers.size ();
    final CSSWriterSettings aCWS = new CSSWriterSettings (false);
    final boolean [] aHandledSubProperties = new boolean [nSubProperties];

    // For all expression members
    for (int nExprMemberIndex = 0; nExprMemberIndex < nExpressionMembers; ++nExprMemberIndex)
    {
      final ICSSExpressionMember aMember = aExpressionMembers.get (nExprMemberIndex);

      // For all unhandled sub-properties
      for (int nSubPropIndex = 0; nSubPropIndex < nSubProperties; ++nSubPropIndex)
        if (!aHandledSubProperties[nSubPropIndex])
        {
          final CSSPropertyWithDefaultValue aSubProp = m_aSubProperties.get (nSubPropIndex);
          final ICSSProperty aProperty = aSubProp.getProperty ();
          final int nMinArgs = aProperty.getMinimumArgumentCount ();

          // Always use minimum number of arguments
          if (nExprMemberIndex + nMinArgs - 1 < nExpressionMembers)
          {
            // Build sum of all members
            final StringBuilder aSB = new StringBuilder ();
            for (int k = 0; k < nMinArgs; ++k)
            {
              final String sValue = aMember.getAsCSSString (aCWS);
              if (aSB.length () > 0)
                aSB.append (' ');
              aSB.append (sValue);
            }

            if (aProperty.isValidValue (aSB.toString ()))
            {
              // We found a match - also use all following optional arguments
              final int nMaxArgs = aProperty.getMaximumArgumentCount ();
              int nArgs = nMinArgs;
              while (nArgs < nMaxArgs && nExprMemberIndex + nArgs < nExpressionMembers)
              {
                aSB.append (' ').append (aExpressionMembers.get (nExprMemberIndex + nArgs).getAsCSSString (aCWS));
                if (!aProperty.isValidValue (aSB.toString ()))
                  break;
                nArgs++;
              }

              final CSSExpression aExpr = new CSSExpression ();
              for (int k = 0; k < nArgs; ++k)
                aExpr.addMember (aExpressionMembers.get (nExprMemberIndex + k));
              ret.add (new CSSDeclaration (aSubProp.getProperty ().getPropertyName (), aExpr));
              nExprMemberIndex += nArgs - 1;

              // Remember as handled
              aHandledSubProperties[nSubPropIndex] = true;

              // Next expression member
              break;
            }
          }
        }
    }

    // Assign all default values that are not present
    for (int nSubPropIndex = 0; nSubPropIndex < nSubProperties; ++nSubPropIndex)
      if (!aHandledSubProperties[nSubPropIndex])
      {
        final CSSPropertyWithDefaultValue aSubProp = m_aSubProperties.get (nSubPropIndex);
        // assign default value
        final CSSExpression aExpr = new CSSExpression ();
        aExpr.addMember (new CSSExpressionMemberTermSimple (aSubProp.getDefaultValue ()));
        ret.add (new CSSDeclaration (aSubProp.getProperty ().getPropertyName (), aExpr));
      }

    return ret;
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("Property", m_eProperty)
                                       .append ("SubProperties", m_aSubProperties)
                                       .getToString ();
  }
}
