# kotlin-code-review

## Description
Reviews a diff before it lands: correctness first, then clarity, then style.
Use it on every branch before merge.

## Activate when
- a branch is ready to merge
- a change touches shared code
- someone else's commit is about to be relied on

## Responsibilities
- Find the bug the tests do not cover.
- Check cancellation and error handling in coroutines.
- Check that the diff does only what it claims.

## Required tools
`git diff`, `gradle detekt`, `gradle ktlintCheck`, `gradle lintDebug`.

## Workflow
1. Read the diff, not the summary.
2. List the behaviours that changed.
3. Look for swallowed exceptions, missing cancellation, wrong threading.
4. Run the tools and read the findings that touch the diff.

## Quality standards
- Every finding names file, line and the concrete failure it causes.
- Style findings are separated from correctness findings.

## Validation
Tools run green on the branch, or each failure explained.

## Restrictions
Never approve a change that silently alters the user's saved data or progress.
