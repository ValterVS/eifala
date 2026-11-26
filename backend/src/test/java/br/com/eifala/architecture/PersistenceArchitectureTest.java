package br.com.eifala.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.repository.Repository;

/**
 * Layering rules introduced with persistence (see docs/persistence.md and ADR 0006):
 * domain &lt;- application ports &lt;- infrastructure, with infrastructure private to its module.
 * The domain rules in {@link DomainArchitectureTest} remain unchanged.
 */
class PersistenceArchitectureTest {

    private static final String ROOT = "br.com.eifala";

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importProductionClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    @Test
    void jpaEntitiesLiveInPersistenceInfrastructureAndAreNotPublic() {
        classes().that().areAnnotatedWith(Entity.class)
                .should().resideInAPackage(ROOT + "..infrastructure.persistence..")
                .andShould().notBePublic()
                .check(productionClasses);
    }

    @Test
    void springDataRepositoriesLiveInPersistenceInfrastructureAndAreNotPublic() {
        classes().that().areAssignableTo(Repository.class).and().areInterfaces()
                .should().resideInAPackage(ROOT + "..infrastructure.persistence..")
                .andShould().notBePublic()
                .check(productionClasses);
    }

    @Test
    void applicationPortsDoNotDependOnInfrastructureOrPersistenceFrameworks() {
        noClasses().that().resideInAPackage(ROOT + "..application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        ROOT + "..infrastructure..", "jakarta.persistence..", "org.hibernate..",
                        "org.springframework.data..", "org.springframework.jdbc..")
                .check(productionClasses);
    }

    @Test
    void domainDoesNotDependOnApplicationOrInfrastructure() {
        noClasses().that().resideInAPackage(ROOT + "..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(ROOT + "..application..", ROOT + "..infrastructure..")
                .check(productionClasses);
    }

    @ParameterizedTest
    @ValueSource(strings = { "identity", "workspace", "contact", "integration", "conversation", "messaging" })
    void moduleInfrastructureIsOnlyUsedInsideItsModule(String module) {
        noClasses().that().resideOutsideOfPackage(ROOT + "." + module + "..")
                .should().dependOnClassesThat().resideInAPackage(ROOT + "." + module + ".infrastructure..")
                .check(productionClasses);
    }

    @ParameterizedTest
    @ValueSource(strings = { "identity", "workspace", "contact", "integration", "conversation", "messaging" })
    void moduleInfrastructureDoesNotUseOtherModulesInfrastructure(String module) {
        noClasses().that().resideInAPackage(ROOT + "." + module + ".infrastructure..")
                .should().dependOnClassesThat().resideInAnyPackage(otherModulesInfrastructure(module))
                .check(productionClasses);
    }

    @Test
    void sharedKernelDependsOnNoBusinessModule() {
        classes().that().resideInAPackage(ROOT + ".shared..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", ROOT + ".shared..")
                .check(productionClasses);
    }

    @Test
    void persistenceAdaptersImplementApplicationPorts() {
        classes().that().resideInAPackage(ROOT + "..infrastructure.persistence..")
                .and().haveSimpleNameEndingWith("RepositoryAdapter")
                .should().implement(DescribedPredicate.describe(
                        "a repository port in ..application.port..",
                        (JavaClass port) ->
                                port.getPackageName().contains(".application.port")))
                .check(productionClasses);
    }

    private static String[] otherModulesInfrastructure(String module) {
        return Stream.of("identity", "workspace", "contact", "integration", "conversation", "messaging")
                .filter(other -> !other.equals(module))
                .map(other -> ROOT + "." + other + ".infrastructure..")
                .toArray(String[]::new);
    }
}
