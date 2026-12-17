# FW Chance

Leave it to chance. An offline native Android randomness toolbox with persistent random alarms, optional task deadlines, and user-defined consequences.

- Random timers with separate minimum and maximum units, saved independently; repeated or one-shot, optional quantities or random routines, countdown visibility, snooze, pause and acknowledgement.
- Optional timed tasks: choose fixed or random completion windows, silence the notification without completing the task, mark completion, automatically record timeout and randomly choose an optional user-entered consequence. Repetition begins after completion or failure.
- Number generator, dice, weighted wheel, item picker, coin, list shuffle, team generator, palettes, and playing-card draws. Saved named lists, recent history, blue/red accents and optional haptics.
- Local storage only, no network access or accounts.

Android 26+, SDK 35, Java 17. Android exact-alarm and notification permission may be required. Swiping recent apps does not cancel system alarms; device force-stop, restrictions, notification settings or power management may prevent or delay delivery. Boot recovery starts after Android delivers BOOT_COMPLETED (typically after unlock).

Build with Gradle 8.9: `gradle :app:testDebugUnitTest :app:lintDebug :app:assembleRelease`. Do not install or distribute a debug APK as the permanent identity. Use the owner-controlled permanent signing setup and candidate workflow in this repository, then verify the certificate and device behavior before public promotion.

Task and consequence text supports parenthesized inclusive integer ranges; e.g. `Read (5-10) pages for (2-5) minutes`. Each placeholder is drawn independently when the task or consequence is issued. Add, edit, remove, bulk edit or preview entries, and insert a range without needing to type the syntax. Dice offers presets, custom sides, a count stepper and graphical dice.

Signed numeric inputs include a dedicated ± button for each bound. Example: `(-5-4) candies next round` draws a whole number from negative five to positive four, inclusive. Both-negative ranges such as `(-10--5)` work too. Duration, count and weight fields remain non-negative.

Each timer can restrict running to local active hours and selected days of the week. Both reminder and task-deadline countdowns count only active time; off-hours are skipped with no catch-up backlog. An overnight window belongs to its starting day; matching start and end means all day on the selected days. Any existing timer is unrestricted until this option is enabled.

### Limit mode
In Numbers or a timer, enable **Limit running total**, set the lowest and highest allowed total, starting balance, and signed draw range (for example -5 to 5). Each result is a change, not the new total. At a limit the result moves inward if possible; if the change range cannot fit, the app reports no valid change and leaves the balance unchanged. Each timer and Numbers maintains its own saved total. For task/consequence text, select **Count towards running total** when inserting a range, or enter `(balance:-5-4)`. Ordinary parentheses ranges remain independent. A balance change takes effect when issued; snoozing never draws again.

### Total quota
Choose **Set an all-time maximum** to keep a persistent allowance (e.g. 100 with a draw of 5–10). Positive results consume it. With **Allow a smaller final draw**, 3 remaining produces 3 instead of an impossible 5–10. With **Negative results return items to the quota**, signed negative results reduce the used count, and refillable draws move inward at either boundary if possible. Otherwise negative results do not replenish the allowance. A timer stops after its final task/acknowledgement when no valid quota draw remains, and can be reset/restarted. For task or consequence ranges select **Count towards total quota** or enter `(quota:5-10)`. Ordinary ranges remain independent. Direct numbers use either running balance or quota; different marked ranges can use both independent totals in a task. Quota is per timer, with a separate standalone Numbers quota.

### Weighted picker and stock
The Item Picker offers Equal chance, Weighted chance and Stock quantities. Edit each item to set the value for the selected mode; weights and stock are separate. In weighted mode, 30 vs 3 gives about 90.9% vs 9.1% on the next pick. Without replacement means distinct entries within one batch; disabling it permits repeated picks. In stock mode each picked unit reduces that item's count, changes the next-pick probabilities, and persists the current working list. Zero stock/weight is excluded in its respective mode. Restock restores each last-set stock quantity. Named picker lists are manually saved snapshots, copied from legacy lists on first use; picker stock and weights are independent of the shuffler and team generator. Wheel options show relative weight and next-spin chance, with zero-weight options disabled; positive slice size matches selection probability.
