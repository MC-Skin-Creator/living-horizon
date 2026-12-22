<!--
The messages .github/scripts/announce-testers.js posts in the testers' Discord forum for a
pull request labelled `testing-pr` or `testing-pr-ping`, before it merges (build.yml,
testing-pr.yml): one post per pull request, opened by its first build, then a reply per
later build. Edit the text under each heading; keep the headings. Each message is Discord
Markdown, 2000 characters at most.

Placeholders:
  {ping}     the testers' role mention (DISCORD_ROLE_TESTERS) with the `testing-pr-ping`
             label, "Testers" with `testing-pr` (no ping) or without a role
  {pr}       the pull request's number, e.g. 512
  {title}    its title
  {link}     its page on GitHub
  {version}  this build, e.g. 0.22.1-pr.512.1
  {base}     the version it previews, e.g. 0.22.1
  {onto}     what the change is built on: "the latest release" into main, "the current
             development version" into any other branch
  {url}      the pre-release's page on GitHub, where the jars are
  {since}    the build before, e.g. v0.22.1-pr.512.1 (next and next-empty only)

The pull request's own changelog entries follow the announcement in messages of their own:
"# Server" / "# Client", "**Added**" / "**Changed**" / "**Fixed**" / "**Compatibility**".
-->

## title

Living Horizon PR #{pr}: {title}

## first

Hello {ping}, a change is ready for testing before it is merged: **{title}**

🔗 Download: {url}
📝 Pull request: <{link}>

This build is **v{version}**: {onto} with this change on top. Back up your worlds before trying it.

What it changes is below, please keep your feedback in this post 👇

## first-empty

Hello {ping}, a change is ready for testing before it is merged: **{title}**

🔗 Download: {url}
📝 Pull request: <{link}>

This build is **v{version}**: {onto} with this change on top. Back up your worlds before trying it.

Please keep your feedback in this post 👇

## next

Hello {ping}, a new build of this change is available: **v{version}**

🔗 Download: {url}

What changed since {since} is below 👇

## next-empty

Hello {ping}, a new build of this change is available: **v{version}**

🔗 Download: {url}

No new changelog entry since {since}.
