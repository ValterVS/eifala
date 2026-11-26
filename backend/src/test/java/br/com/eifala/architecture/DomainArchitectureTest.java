package br.com.eifala.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Enforces the modular-monolith boundaries defined for the domain (see docs/domain.md and ADR 0002).
 * ArchUnit fails a rule whose "that()" clause matches no class, so these rules cannot pass vacuously.
 */
class DomainArchitectureTest {

    private static final String ROOT = "br.com.eifala";
    private static final String DOMAIN = ROOT + "..domain..";

    /** Allowed dependencies between domain packages. Anything not listed is forbidden. */
    private static final Map<String, String[]> ALLOWED_DOMAIN_DEPENDENCIES = Map.of(
            "shared", new String[] {},
            "identity", new String[] { "shared" },
            "workspace", new String[] { "shared" },
            "contact", new String[] { "shared" },
            "integration", new String[] { "shared" },
            "conversation", new String[] { "shared", "contact", "integration" },
            "messaging", new String[] { "shared", "contact", "conversation" });

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importProductionClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    @ParameterizedTest
    @ValueSource(strings = { "shared", "identity", "workspace", "contact", "integration", "conversation", "messaging" })
    void inspectsEveryDomainModule(String module) {
        assertThat(productionClasses.stream()
                .map(JavaClass::getPackageName)
                .filter(name -> name.equals(ROOT + "." + module + ".domain")))
                .as("classes found in module %s", module)
                .isNotEmpty();
        assertThat(ALLOWED_DOMAIN_DEPENDENCIES).containsKey(module);
    }

    @Test
    void everyDomainPackageHasDeclaredBoundaries() {
        var domainModules = productionClasses.stream()
                .map(JavaClass::getPackageName)
                .filter(name -> name.endsWith(".domain"))
                .map(name -> name.substring(ROOT.length() + 1, name.length() - ".domain".length()))
                .collect(Collectors.toSet());

        assertThat(ALLOWED_DOMAIN_DEPENDENCIES.keySet()).containsExactlyInAnyOrderElementsOf(domainModules);
    }

    @Test
    void domainDependsOnlyOnJavaStandardLibraryAndDomain() {
        classes().that().resideInAPackage(DOMAIN)
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMAIN)
                .check(productionClasses);
    }

    @Test
    void domainDoesNotDependOnSpring() {
        noClasses().that().resideInAPackage(DOMAIN)
                .should().dependOnClassesThat().resideInAPackage("org.springframework..")
                .check(productionClasses);
    }

    @Test
    void domainDoesNotDependOnPersistenceFrameworks() {
        noClasses().that().resideInAPackage(DOMAIN)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jakarta.persistence..", "javax.persistence..", "org.hibernate..", "java.sql..",
                        "org.flywaydb..", "org.postgresql..")
                .check(productionClasses);
    }

    @Test
    void domainDoesNotDependOnJackson() {
        noClasses().that().resideInAPackage(DOMAIN)
                .should().dependOnClassesThat().resideInAnyPackage("com.fasterxml.jackson..", "tools.jackson..")
                .check(productionClasses);
    }

    @Test
    void domainDoesNotDependOnWebOrInfrastructure() {
        noClasses().that().resideInAPackage(DOMAIN)
                .should().dependOnClassesThat().resideInAnyPackage(
                        ROOT + ".platform..", "jakarta.servlet..", "io.swagger..", "org.springdoc..")
                .orShould().dependOnClassesThat().haveSimpleNameEndingWith("Controller")
                .check(productionClasses);
    }

    @Test
    void modulesAreFreeOfCycles() {
        slices().matching(ROOT + ".(*)..")
                .should().beFreeOfCycles()
                .check(productionClasses);
    }

    @Test
    void domainModulesRespectDeclaredBoundaries() {
        ALLOWED_DOMAIN_DEPENDENCIES.forEach((module, allowed) -> {
            String[] packages = new String[allowed.length + 2];
            packages[0] = "java..";
            packages[1] = ROOT + "." + module + ".domain..";
            for (int i = 0; i < allowed.length; i++) {
                packages[i + 2] = ROOT + "." + allowed[i] + ".domain..";
            }
            classes().that().resideInAPackage(ROOT + "." + module + ".domain..")
                    .should().onlyDependOnClassesThat().resideInAnyPackage(packages)
                    .check(productionClasses);
        });
    }
}
