// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.base;

import com.appslandia.common.base.InitializingObject;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.Asserts;

/**
 *
 * @author Loc Ha
 *
 */
public class SortModel extends InitializingObject {
  public static final String REQUEST_ATTRIBUTE_ID = "__sort_model";

  public static final String PARAM_SORT_BY = "__sort_by";
  public static final String PARAM_SORT_ASC = "__sort_asc";

  final SortConfig config;
  private SortState state;

  public SortModel(SortConfig config) {
    this.config = Arguments.notNull(config);
  }

  @Override
  protected void init() throws Exception {
    Asserts.notNull(state, "state is required.");
  }

  public SortModel setState(String sortBy, Boolean sortAsc) {
    assertNotInitialized();

    sortBy = ((sortBy != null) && config.hasField(sortBy)) ? sortBy : null;
    sortAsc = (sortBy != null) ? ((sortAsc != null) ? sortAsc : config.getSortAsc(sortBy)) : null;

    state = new SortState(sortBy, sortAsc);
    return this;
  }

  public SortConfig getConfig() {
    initialize();
    return config;
  }

  public SortState getState() {
    initialize();
    return state;
  }

  public boolean hasField(String fieldName) {
    initialize();

    Arguments.notNull(fieldName);
    return config.hasField(fieldName);
  }

  public Boolean nextSortAsc(String fieldName) {
    initialize();

    Arguments.notNull(fieldName);
    Arguments.isTrue(config.hasField(fieldName), "fieldName is invalid.");

    return state.isSortBy(fieldName) ? !state.isSortAsc() : null;
  }

  public String getSortClass(String fieldName) {
    initialize();

    Arguments.notNull(fieldName);
    Arguments.isTrue(config.hasField(fieldName), "fieldName is invalid.");

    if (state.isSortBy(fieldName)) {
      return state.isSortAsc() ? "l-sortable l-sort-asc" : "l-sortable l-sort-desc";
    }
    return "l-sortable l-sort-none";
  }
}
