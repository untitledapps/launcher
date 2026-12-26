# Security

Untitled Launcher has no server and no account: what it reads and what it learns stay on the phone.
It goes online only for what you turn on:

- **Weather**: Open-Meteo gets the place you picked, or where you are rounded to about a kilometer.
- **Currencies**: [Frankfurter](https://frankfurter.dev) gives the European Central Bank's rates, never the amounts you type.
- **Web suggestions**: your search engine gets what you type, never in private search.
- **"Check for updates"**: once a day, it asks GitHub for the latest version.

If you find a problem (data that leaks out, a hidden app that shows up, an exported component other
apps can abuse), please report it privately through
[GitHub's private vulnerability reporting](https://github.com/untitledapps/launcher/security/advisories/new)
rather than in a public issue.

Only the latest release gets fixes.
