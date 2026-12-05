# Changelog

All notable changes to Zygarde will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and the Zygarde 4.x series targets Spring Boot 4.x. Check the Java requirement for each release.

## [Unreleased]

## [4.1.0] - 2026-12-06

### Changed

- Java 25 is required to build and run Zygarde 4.1.0. Applications on Java 24 can continue using Zygarde 4.0.0.
- Updated to Spring Boot 4.2.0, Spring Cloud 2026.0.0, Kotlin 2.4.21, KSP 2.3.14, and Gradle 9.2.1.
- A JPA `selectOne` scalar projection can now throw `IncorrectResultSizeDataAccessException` when several rows match,
  even when they contain the same projected value. Use `distinct()` when those values should count as one result.

## [4.0.0] - 2026-10-08

### Changed
- Upgraded the framework, code generators, and samples to Spring Boot 4.0.8, Spring Cloud 2025.1.3, Kotlin 2.2.20, and Java 24.
- Migrated JSON support to Jackson 3 and updated Spring Data JPA, Web MVC, GraphQL, and test integrations for Boot 4.
- Updated KAPT and KSP compile testing, regenerated DSL sample output, and added detekt 2 baselines.
- See `doc/spring-boot-4-upgrade.md` for compatibility and verification details.

### Fixed
- Model mapping, GraphQL projection, and sortable-field DSLs no longer fail with `KotlinReflectionInternalError` when a
  property reference compiled by Kotlin 2.3+ points to an intersection override, such as `name` of an enum implementing
  `OptionEnum`. New `javaFieldOrNull`, `javaGetterOrNull`, and `resolvable` helpers in `zygarde.core.extension.reflect`
  fall back to the owner class's member properties; `MapToObjectTransformer` uses them as well.

## [3.3.1] - 2026-08-18

### Added
- `logUnknownException` in `ApiExceptionHandler` is now `protected open` so subclasses can customize
  unknown exception logging as well.

## [3.3.0] - 2026-08-18

### Added
- `ApiExceptionHandler` business exception logging is now configurable via `zygarde.api.business-exception-log.level`
  (`TRACE`/`DEBUG`/`INFO`/`WARN`/`ERROR`/`OFF`, default `INFO`) and `zygarde.api.business-exception-log.include-stack-trace`
  (default `true`). Defaults preserve the previous behavior (INFO with full stack trace).
- `logBusinessException` and `businessExceptionLogMessage` in `ApiExceptionHandler` are now `protected open`
  so subclasses can fully customize business exception logging.
- `BusinessException` is now `open` and provides `BusinessException.noStackTrace(...)` factories plus a protected
  full-control constructor (`writableStackTrace = false`) to create exceptions without capturing a stack trace.

## [3.2.1] - 2026-08-10

### Added
- Added model-mapping codegen DSL support for declaring request-specific sortable fields.
- Added type-safe nested relation paths such as `sortableField(Book::author, Author::age)` for ManyToOne sorting.
- Generated request-specific OpenAPI enums for `sorts[].field` while preserving `SortField.field` as a runtime string.

## [3.2.0] - 2026-08-10

### Added
- Added SQL API codegen validation rules with access to the parsed JSqlParser AST for queries, page count queries, and commands.
- Scoped query fields now use `ScopeFilter`: `All` explicitly skips a predicate, while `Of(values)` applies one.
- Scoped query properties support `IN`, `NOT_IN`, `IS_NULL`, and `IS_NOT_NULL` through `@get:ScopeOp`.
- `inListStrict` preserves the existing null behavior while making an empty collection match nothing.
- Missing-scope DAO calls now resolve to error-deprecated placeholders with an entity-specific migration hint.

### Changed
- **Generated ScopedQueries API and ABI:** membership properties changed from `Collection<T>` to `ScopeFilter<T>`.
  This changes the primary constructor, property getters, data-class `componentN`, `copy`, and their JVM signatures;
  regenerate scopes and recompile all consumers together. Existing scalar and collection constructor calls remain
  source-compatible when their first membership field is supplied. If every membership field is optional,
  compatibility constructors require that first field to avoid overload ambiguity. Replace an intentional empty-list
  bypass with `ScopeFilter.All`; `ScopeFilter.Of(emptyList())` and compatibility constructors receiving an empty
  collection now match nothing. Nullable membership properties are non-null `ScopeFilter<T>` values defaulting to
  `ScopeFilter.All`; compatibility calls using a literal `null` resolve without constructor ambiguity and retain the
  previous skip-predicate behavior.
- Adding `inListStrict` expands the public `ConditionAction` API. It has a default implementation so direct
  implementors remain source-compatible, but consumers and custom implementations should still be recompiled together.
- JSqlParser is now an API dependency of SQL API codegen because custom validation rules receive its `Statement` AST.
- The generated combined `Dao` uses mutable `@Autowired lateinit` fields instead of constructor parameters. Normal
  Spring-injected call sites are unchanged, but consumers that manually construct `Dao` must migrate.
- Generated `StaticOptionDto` is now a mutable plain class populated by the generated controller instead of a data class
  with self-populating constructor defaults. Its OpenAPI and JSON field shape is unchanged, but constructor arguments,
  `copy`, destructuring, and value-based data-class equality are no longer available.

### Fixed
- Prevented combined DAO generation from exceeding the JVM constructor parameter limit in projects with roughly 250 DAOs.
- Prevented static option generation from exceeding the JVM 64 KB method-size limit with roughly 150 or more annotated enums.
- Disabled unused Spring Boot distribution tasks for SQL API codegen so clean repository builds have explicit task dependencies.

## [3.1.0] - 2026-05-29

### Added
- Added SQL API DSL support for server-side context parameters through `SqlApiContextParamResolver`.
- Added generated SQL API service implementation binding for context parameters resolved by Spring bean type or bean name.
- Added SQL API documentation covering query, command, pagination, parameter sources, context resolvers, and code generation properties.
- Comprehensive documentation site with MkDocs Material
- Automated documentation deployment via GitHub Actions

### Changed
- SQL API generated contracts now keep context parameters out of request DTOs, API interfaces, Feign interfaces, controllers, and service interfaces.
- SQL API validation now accepts context parameters in main SQL and paged count SQL while still rejecting unused declarations.
- Improved documentation structure and organization

### Fixed
- Various documentation improvements and corrections

## [1.0.0] - 2024-01-01

### Added
- Initial release of Zygarde framework
- KAPT-based code generation for JPA entities
- Type-safe search DSL for JPA queries
- Enhanced DAO interfaces with search capabilities
- Entity base classes (AutoLongIdEntity, AutoIntIdEntity)
- Model mapping DSL for DTO generation
- WebMVC DSL for REST API generation
- Exception handling utilities
- Request tracing support
- Pagination and sorting helpers
- Envers integration for entity auditing
- JWT authentication utilities
- Jackson JSON serialization configuration
- Email sending utilities

### Features

#### JPA Extensions
- `@ZyModel` annotation for code generation
- Type-safe search DSL
- Enhanced DAO with search, remove, exists, and count operations
- Support for complex queries with AND/OR logic
- Automatic join resolution for relationships
- Search action types (String, Comparable, Boolean)

#### Code Generation
- KAPT annotation processor for DAOs and search DSL
- DSL-based model mapping generation
- DSL-based web API generation
- Configurable DAO naming and inheritance
- Aggregated Dao component generation

#### Web & REST
- Global exception handling with `ApiExceptionHandler`
- Custom exception mapper support
- Request tracing with `ApiTracingContext`
- Standardized error responses
- Bean validation integration
- CORS configuration helpers

#### Model Mapping
- Declarative DTO mapping definitions
- Entity-to-DTO and DTO-to-Entity mappings
- Reference and collection mapping
- Custom value providers
- Validation annotation support
- Field-level transformations

### Supported Technologies
- Kotlin 1.8.22
- Spring Boot 2.7.14
- Gradle 7.x+ (Kotlin DSL)
- JDK 8+
- JUnit Platform
- Kotest
- MockK

## Release Notes Template

Use this template for future releases:

```markdown
## [X.Y.Z] - YYYY-MM-DD

### Added
- New features

### Changed
- Changes to existing functionality

### Deprecated
- Soon-to-be removed features

### Removed
- Removed features

### Fixed
- Bug fixes

### Security
- Security fixes
```

## Version History

- **3.2.1** (2026-08-10) - Request-specific sortable-field enums and type-safe relation sort paths
- **3.2.0** (2026-08-10) - Scoped query hardening, SQL AST validation, and JVM-limit-safe code generation
- **3.1.0** (2026-05-29) - SQL API context parameter resolvers
- **1.0.0** (2024-01-01) - Initial release

---

For upgrade instructions and migration guides, see the [documentation](https://zygarde-projects.github.io/zygarde/).

[Unreleased]: https://github.com/zygarde-projects/zygarde/compare/4.1.0...HEAD
[4.1.0]: https://github.com/zygarde-projects/zygarde/compare/4.0.0...4.1.0
[4.0.0]: https://github.com/zygarde-projects/zygarde/releases/tag/4.0.0
[3.2.1]: https://github.com/zygarde-projects/zygarde/compare/3.2.0...3.2.1
[3.2.0]: https://github.com/zygarde-projects/zygarde/compare/3.1.2...3.2.0
[3.1.0]: https://github.com/zygarde-projects/zygarde/compare/3.0.3...3.1.0
[1.0.0]: https://github.com/zygarde-projects/zygarde/releases/tag/v1.0.0
