---
status: accepted
---

# Present Applicable Announcements as a runtime queue

Permit any number of enabled All-Customer and Targeted Announcements, including overlapping Targeted recipient sets, and have the Server return every Applicable Announcement in authoritative scope/publication order. Mobile loads that complete list once, presents it as a fixed queue, and records confirm or close actions by Announcement ID only for the current application runtime; this supersedes ADR-0029 because operations control announcement volume and the product now prefers sequential presentation over resolving one Current Announcement.
