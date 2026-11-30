OGP2
====

Open Geoportal v2

There is some basic installation and configuration material in the following link, as well as a couple of brief examples of customizations (create a custom column for a layer table and change the content of the row expansion (currently preview tools)).  The examples also have some info about how the application is put together.

[basic installation and configuration](https://docs.google.com/a/tufts.edu/document/d/1eiUHulB4N0iWV_OZAyVwuJr6HAE6DqOi0nz5cP0a7LE/edit?pli=1#)

This project is licensed under GPL v3.

## Container image

CI publishes `ghcr.io/opengeoportal/ogp2` after the tests pass: the `main` tag follows the main
branch, and release tags `vX.Y.Z` publish `X.Y.Z` and `X.Y`. To build it locally:

```
docker build -t opengeoportal .
```

The image runs the jar on Java 21 as uid 10001, from the working directory `/usr/local/geoportal`.
Mount the deployment's directories at the same paths as on a host install:

| Path | Contents |
|---|---|
| `/usr/local/geoportal/config` | `application-<profile>.properties` and the logback config (read-only) |
| `/usr/local/geoportal/logs` | log files |
| `/usr/local/geoportal/local_resources` | site-specific files served before the built-in ones, e.g. `local/local.css` (read-only) |

Pass a writable temp directory with `JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=...` and the profile as an
argument, e.g. `--spring.profiles.active=prod`.
