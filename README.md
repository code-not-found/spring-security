# Spring Security Tutorials

[![Build](https://github.com/code-not-found/spring-security/actions/workflows/build.yml/badge.svg)](https://github.com/code-not-found/spring-security/actions/workflows/build.yml)
[![CodeQL](https://github.com/code-not-found/spring-security/actions/workflows/codeql.yml/badge.svg)](https://github.com/code-not-found/spring-security/actions/workflows/codeql.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-security&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-security)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_spring-security&metric=coverage)](https://sonarcloud.io/summary/new_code?id=code-not-found_spring-security)
[![MIT licensed](https://img.shields.io/badge/license-MIT-blue.svg)](./LICENSE)

Hands-on tutorials that get you up and running with [Spring Security](https://spring.io/projects/spring-security) in record time.

Every tutorial is a **self-contained Maven project** with a detailed explanation, working source code and tests that prove it works. Each tutorial's `README.md` sits right next to the code and walks you through it step by step. It includes a **Run it** section that shows you how to start the application and try it yourself. All tutorials use **Spring Boot 4.2** and **Java 25**.

## What is Spring Security?

[Spring Security](https://spring.io/projects/spring-security) is the standard framework for securing Spring applications. It takes care of authentication (who is the caller?) and authorization (what may the caller do?), and protects against common attacks out of the box.

Spring Boot sets up Spring Security with sensible defaults, so you only add the configuration your application needs.

## Tutorials

The tutorials are ordered as a learning path. If you are new to Spring Security, start at the top.

_Would you like to see another tutorial? [Open an issue](https://github.com/code-not-found/spring-security/issues)._

### Basics

| Tutorial | What you will learn |
| --- | --- |
| [Spring Security Hello World Example](spring-security-hello-world/README.md) | Secure a hello world web app with a `SecurityFilterChain` that opens a welcome page to everyone, restricts an admin page to users with the role `ADMIN`, requires a login for every other page, and adds form login and logout. Test the rules with MockMvc |

## Requirements

* A JDK 25. A free open source build is available from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25). Spring Boot 4 runs on Java 17 and higher, so an older JDK works if you change the `java.version` property in the `pom.xml`.
* Nothing else: every project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/), so you build it with `./mvnw verify` (`mvnw verify` on Windows). Run `./mvnw verify` in the repository root to build all tutorials at once. The tests run against the application in the same JVM.

## References

* [Spring Security - Project](https://spring.io/projects/spring-security)
* [Spring Security - Reference Documentation](https://docs.spring.io/spring-security/reference/index.html)
* [GitHub - spring-projects/spring-security](https://github.com/spring-projects/spring-security)
* [Stack Overflow - Spring Security Questions](https://stackoverflow.com/questions/tagged/spring-security)
* [Reddit - r/SpringBoot](https://www.reddit.com/r/SpringBoot/)
