# android-security

## Description
Protects secrets, user data and Firebase rules, and watches dependency risk.

## Activate when
- a key, token or credential is involved
- Firestore rules or auth change
- a dependency is added or upgraded

## Responsibilities
- No secret in a git-tracked file; secrets come from the environment.
- Firestore rules are tested, not assumed.
- Auth state gates data, not just screens.
- Dependencies stay on maintained versions.

## Required tools
The Secrets Gradle Plugin, firestore.rules with the Firebase emulator suite
when it runs cleanly, `gradle dependencies`, and the repository history.

## Workflow
1. Look for the secret in the diff, then in history.
2. Check the rule change against the emulator tests.
3. Confirm no debug logging prints user content.
4. Record the risk and the fix.

## Quality standards
- A leaked key is rotated, not hidden.
- Rules deny by default.
- No logging of tokens, emails or article text.

## Validation
Rules tests green, lint clean on the security checks, no secret in the diff.

## Restrictions
Never place credentials in a tracked file, a screenshot, or a report.
