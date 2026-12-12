// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.Asserts;

/**
 *
 * @author Loc Ha
 *
 */
public class SortState {

  final String sortBy;
  final Boolean sortAsc;

  public SortState(String sortBy, Boolean sortAsc) {
    this.sortBy = sortBy;
    this.sortAsc = sortAsc;
  }

  public boolean isSortBy(String fieldName) {
    Arguments.notNull(fieldName);
    return fieldName.equalsIgnoreCase(sortBy);
  }

  public String getSortBy() {
    return sortBy;
  }

  public Boolean getSortAsc() {
    return sortAsc;
  }

  public boolean isSortAsc() throws IllegalStateException {
    return Asserts.notNull(sortAsc, "sortAsc is null.");
  }
}
