package io.k9ops.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Enforces the modular-monolith package boundaries. */
@AnalyzeClasses(packages = "io.k9ops", importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsIndependent = noClasses()
            .that().resideInAPackage("io.k9ops.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "io.k9ops.application..", "io.k9ops.adapters..", "io.k9ops.web..",
                    "io.k9ops.cli..", "io.k9ops.config..");

    @ArchTest
    static final ArchRule domainHasNoFrameworkDependency = noClasses()
            .that().resideInAPackage("io.k9ops.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "com.fasterxml..");

    @ArchTest
    static final ArchRule applicationDoesNotDependOnOuterLayers = noClasses()
            .that().resideInAPackage("io.k9ops.application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "io.k9ops.adapters..", "io.k9ops.web..", "io.k9ops.cli..", "io.k9ops.config..");

    @ArchTest
    static final ArchRule webDoesNotDependOnAdapters = noClasses()
            .that().resideInAPackage("io.k9ops.web..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "io.k9ops.adapters..", "io.k9ops.cli..");

    @ArchTest
    static final ArchRule cliDoesNotDependOnWeb = noClasses()
            .that().resideInAPackage("io.k9ops.cli..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "io.k9ops.web..", "io.k9ops.adapters..");
}
