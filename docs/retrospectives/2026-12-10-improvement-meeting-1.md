# Improvement meeting 1 — 2026-12-10

Participants: İbrahim Yağız Gökay (notes), Emir Furkan Oymak, İsmet Özkan

Around 15:00, in front of block C of the Faculty of Engineering, after the Software Engineering lecture. A short meeting; the notes below are all that was recorded. Work item: LIB-16.

## Data reviewed
The table in [flow-metrics.md](../kanban/flow-metrics.md) on `main` was still empty at the meeting, so no figures were discussed.

## What went well
Not recorded.

## Problems
- Two of the three agenda points are one problem: the board does not show the real state. Updating the board in batches and not flagging blocked items have the same cause.
- The second topic is review time.
- Without data, a 15–20 minute meeting is not enough, and the discussion rests on opinions instead of figures.

## Actions
All decisions were taken by the whole team.

| Action | Owner | Due | How we will check the effect |
|---|---|---|---|
| The improvement meeting is not held only to close LIB-16: its purpose is 2–3 decisions that make the team work differently in the next week | Whole team | Not set | Not set |
| Before each improvement meeting, someone fills in the weekly figures from Jira (items finished, how long cards took, the item waiting longest), so that 20 minutes is enough and the discussion rests on data | Whole team | Not set | Not set |
| Treat "the board does not show the real state" as one topic and review time as a second, so that time is left for what went well and for the results of PI-1 and PI-2 | Whole team | Not set | Not set |
| Keep to a few decisions (five decisions means none is carried out); each has an owner and a check that can be measured the next week in Jira or GitHub | Whole team | Not set | Not set |
| All three members attend, so that participants and owners are not left empty; the person chairing and the person taking notes are different | Whole team | Not set | Not set |
| Look at the process, not at who updated late, so that the improvement meeting does not turn into a blame meeting | Whole team | Not set | Not set |
| Hold the meeting as early as possible, with at least one week of work before the next one, so that the effect of the decisions can be seen | Whole team | Not set | Not set |

### Owners and checks (set after the meeting, 2026-12-10)
Three of the decisions above were made concrete after the meeting in the team chat. The table below merges the answers of Emir Furkan Oymak and İsmet Özkan, which did not contradict each other.

| Action | Owner | Due | How we will check the effect |
|---|---|---|---|
| Move the card to In Progress when the work starts and to Review when the PR is opened; the member who merges the PR moves the card to Done | Every member, for their own cards; the merging member for Done | Now, from the next work item on | Has the number of items "done" in less than 1 hour gone down? On the check day, do the statuses in Jira match the states of the PRs? |
| First review within 24 hours after a PR is opened; whoever looks first reviews, and a member who cannot review writes that on the PR | The two members other than the author; İsmet Özkan measures | Now | Has the 85th percentile of the time from opening a PR to its first review in GitHub gone below 24 hours? |
| Fill in `flow-metrics.md` with the Jira figures before the meeting | İbrahim Yağız Gökay | One day before the next meeting | Was the table filled in before the meeting, and is the raw data (CSV) file in the folder? |

## Results of previous actions
PI-1 (In Progress WIP limit 3 → 4) and PI-2 (Review WIP limit 2 → 4): not recorded.
