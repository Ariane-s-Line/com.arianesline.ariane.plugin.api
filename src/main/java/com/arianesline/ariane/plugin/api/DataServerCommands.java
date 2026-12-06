package com.arianesline.ariane.plugin.api;

/**
 * The commands a {@link DataServerPlugin} and Ariane exchange through {@link
 * DataServerPlugin#getCommandProperty()}, by their names. The plugin sends a command; Ariane
 * answers {@link #DONE}, or {@link #FAILED} where that command says so.
 */
public enum DataServerCommands {
  /**
   * Opens {@link DataServerPlugin#getSurveyFile()}, then gives the survey to {@link
   * DataServerPlugin#setSurvey} and answers {@link #DONE}.
   *
   * <p>A project file ({@code .tml}, {@code .tmlu}, {@code .json}) replaces the current project.
   *
   * <p>An aggregation ({@code .agr}) is opened in the Aggregator tab and displayed with all its
   * members, in the background: wait for the answer rather than for a fixed time. The survey is the
   * merged one, and its {@code getAggregation()} describes the aggregation. A member that cannot be
   * merged is left out and reports its error; an aggregation that cannot be opened at all is
   * answered with {@link #FAILED}, without a survey. Ariane versions that do not have {@code
   * CaveSurveyInterface.getAggregation()} read an {@code .agr} as a project and fail.
   */
  LOAD,
  DONE,
  SAVE,
  NEW,
  REDRAW,
  SAVE_AS_TML,
  SAVE_AS_JSON,
  /** Ariane's answer to a {@link #LOAD} of an aggregation that could not be opened. */
  FAILED
}
