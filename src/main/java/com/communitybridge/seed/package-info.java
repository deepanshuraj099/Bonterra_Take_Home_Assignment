/**
 * The setup and reset command. Active only in the {@code setup} profile, so normal startup cannot delete data.
 *
 * <p>Read ({@code WorkbookReader}), check ({@code SeedValidator}), then load in one transaction
 * ({@code SeedImporter}). A bad workbook changes nothing.
 */
package com.communitybridge.seed;
