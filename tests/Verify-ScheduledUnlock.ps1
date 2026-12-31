# One UI regression check. Schedule a run, leave the app in Recents, and turn
# off a swipe-only phone. After the run, supply its local minute (MM-dd HH:mm).
param(
    [Parameter(Mandatory)][string]$Serial,
    [Parameter(Mandatory)][ValidatePattern('^\d\d-\d\d \d\d:\d\d$')][string]$Minute,
    [ValidateSet('Recents', 'Notifications', 'Both')][string]$Mode = 'Recents'
)
$ErrorActionPreference = 'Stop'
$events = adb -s $Serial shell "logcat -b events -d -v time -T '${Minute}:00.000' | grep '^${Minute}:' | grep -E 'wm_(create_activity|finish_activity|set_keyguard_shown|set_resumed_activity|task_removed)|notification_cancel.*recentcloser_smoke'"
if ($LASTEXITCODE -ne 0) { throw 'Could not read the scheduled run from the events buffer.' }
$power = adb -s $Serial shell dumpsys power
if ($LASTEXITCODE -ne 0) { throw 'Could not read screen history.' }

function Get-SingleEventTime($lines, $pattern) {
    $hits = @($lines | Where-Object { $_ -match $pattern })
    if ($hits.Count -ne 1 -or $hits[0] -notmatch "${Minute}:\d\d\.\d{3}") {
        throw "Expected exactly one event matching $pattern in $Minute."
    }
    return $Matches[0]
}

$created = Get-SingleEventTime $events 'wm_create_activity.*recentcloser/\.WakeActivity'
$finished = Get-SingleEventTime $events 'wm_finish_activity.*recentcloser/\.WakeActivity'
$on = Get-SingleEventTime $power "$Minute.* ON +application +io\.github\.seojunpark2\.recentcloser"
$off = Get-SingleEventTime $power "$Minute.* OFF accessibility"
if ($created -gt $on -or $on -gt $finished -or $finished -gt $off) {
    throw 'Expected wake, window close and accessibility screen-off in order.'
}

$run = $events | Where-Object { $_ -match "^${Minute}:\d\d\.\d{3}" -and $Matches[0] -ge $created -and $Matches[0] -le $off }
$trace = $run -join ' '
$wake = 'wm_create_activity[^\]]*recentcloser/\.WakeActivity'
$unlocked = 'wm_set_keyguard_shown\([^)]*\): \[0,0,'
$recents = 'wm_set_resumed_activity[^\]]*RecentsActivity'
$closed = 'wm_task_removed[^\]]*recentcloser/\.MainActivity'
if ($trace -notmatch "$wake.*?($unlocked|keyguardGoingAway).*?wm_finish_activity[^\]]*recentcloser/\.WakeActivity") {
    throw 'Wake window closed before Android started dismissing the swipe lock.'
}
$sequence = "$wake.*?$unlocked"
if ($Mode -eq 'Notifications') {
    if ($trace -match "$recents|$closed") { throw 'Notifications-only run affected Recents.' }
} else {
    $removed = Get-SingleEventTime $run $closed
    if ($finished -gt $removed) { throw 'Task removed before wake window closed.' }
    $sequence += ".*?$recents.*?$closed"
}
$canceled = 'notification_cancel[^\]]*recentcloser_smoke'
if ($Mode -eq 'Recents') {
    if ($trace -match $canceled) { throw 'Recents-only run cleared the test notification.' }
} else {
    $cleared = Get-SingleEventTime $run $canceled
    if ($cleared -lt $finished) { throw 'Test notification cleared before wake window closed.' }
    $sequence += ".*?$canceled"
    $active = adb -s $Serial shell cmd notification list
    if ($LASTEXITCODE -ne 0) { throw 'Could not list active notifications.' }
    if ($active -match 'recentcloser_smoke') { throw 'Test notification is still active.' }
}
if ($trace -notmatch $sequence) { throw "Expected unlock followed by the selected actions in order ($Mode)." }
Write-Output "PASS: in-window dismissal, unlock, $Mode, screen-off."
