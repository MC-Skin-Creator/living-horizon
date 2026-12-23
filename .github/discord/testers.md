<!--
The messages .github/scripts/announce-testers.js posts in the testers' Discord forum when a
pull request labelled `testing` or `testing-ping` is merged into develop (testing.yml); a pull
request labelled `testing-pr` has its own, testing-pr.md. Edit the text under
each heading; keep the headings. Each message is Discord Markdown, 2000 characters at most.

Placeholders:
  {ping}     the testers' role mention (DISCORD_ROLE_TESTERS) with the `testing-ping` label,
             "Testers" with `testing` (no ping) or without a role
  {version}  this build, e.g. 0.21.0-dev.990
  {base}     the version it previews, e.g. 0.21.0
  {url}      the pre-release's page on GitHub, where the jars are
  {since}    the build before, e.g. v0.21.0-dev.984 (next and next-empty only)

The changelog follows the announcement in messages of its own: "# Server" / "# Client",
"**Added**" / "**Changed**" / "**Fixed**" / "**Compatibility**", then the entries as the pull requests wrote them.
-->

## title

Living Horizon {base}

## first

Hello {ping}, a new version is available for testing: **v{version}**

🔗 Download: {url}

Some of these changes may hurt your performance. If you notice a drop, please report it. Thank you all!

Changelog below, please keep your feedback in this post 👇

## first-empty

Hello {ping}, a new version is available for testing: **v{version}**

🔗 Download: {url}

Some of these changes may hurt your performance. If you notice a drop, please report it. Thank you all!

Please keep your feedback in this post 👇

## next

Hello {ping}, a new build is available for testing: **v{version}**

🔗 Download: {url}

What changed since {since} is below 👇

## next-empty

Hello {ping}, a new build is available for testing: **v{version}**

🔗 Download: {url}

No new changelog entry since {since}.
