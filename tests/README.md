# Automated tests

Place backend JUnit tests under the corresponding directory in `unit/`,
`integration/`, or `api/`. Maven adds this `tests/` directory as a test source
root and Surefire runs standard JUnit test class names. Test database
connections use the H2 configuration in `src/backend/src/test/resources`.
The API integration tests exercise CSV imports, validation, persistence, and
CSV report responses using the sample data under `data/`.

Run all backend tests from `src/backend` with:

```shell
mvn test
```

`fixtures/` is for test data; `performance/` is reserved for performance tests.
