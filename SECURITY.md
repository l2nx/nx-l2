# Security policy

## Supported versions

There is no release line before 1.0: only the current `main` gets security fixes. If you run an older commit, update to
`main` first and check that the problem is still there.

## Reporting a vulnerability

Report it privately through GitHub: open the repository's **Security** tab and choose **Report a vulnerability**
([how it works](https://docs.github.com/en/code-security/how-tos/report-and-fix-vulnerabilities/report-privately)).
Do not open a public issue, a discussion or a pull request for it.

A useful report says:

- the commit and the component (login server, game server, the link between them, build);
- what an attacker needs: a game client, an account, access to the network or to the host;
- the steps or a proof of concept, and what the attacker gains.

Test against your own server only, never against someone else's.

## What to expect

- The report and the discussion stay in a private advisory that only you and the maintainers see.
- The maintainers confirm the problem or explain why it is not one, and ask there when something is missing.
- A confirmed vulnerability is fixed on `main` before the details become public.
- No response time is guaranteed.

A bug that gives nobody an advantage or access is an ordinary [issue](https://github.com/l2nx/nx-l2/issues).
