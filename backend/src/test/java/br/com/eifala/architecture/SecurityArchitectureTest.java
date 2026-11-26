package br.com.eifala.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.PasswordHasher;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.workspace.application.WorkspaceAccess;
import br.com.eifala.workspace.application.WorkspaceAccessService;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.RestController;

/**
 * Boundaries introduced with authentication and authorization (docs/security.md, ADR 0009):
 * Spring Security stays inside the identity module, controllers never reach persistence or credentials,
 * and the authorized workspace context can only be produced by the workspace application service.
 */
class SecurityArchitectureTest {

    private static final String ROOT = "br.com.eifala";

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importProductionClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    @Test
    void domainDoesNotDependOnSpringSecurity() {
        noClasses().that().resideInAPackage(ROOT + "..domain..")
                .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                .check(productionClasses);
    }

    @Test
    void springSecurityIsConfinedToTheIdentityModuleInfrastructureAndPresentation() {
        noClasses().that().resideOutsideOfPackages(ROOT + ".identity.infrastructure..",
                        ROOT + ".identity.presentation..")
                .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                .check(productionClasses);
    }

    @Test
    void applicationLayersDoNotDependOnWebOrSecurityInfrastructure() {
        noClasses().that().resideInAPackage(ROOT + "..application..")
                .should().dependOnClassesThat().resideInAnyPackage("jakarta.servlet..", "org.springframework.web..",
                        "org.springframework.security..", ROOT + "..presentation..")
                .check(productionClasses);
    }

    @Test
    void controllersLiveInPresentationOrPlatform() {
        classes().that().areAnnotatedWith(RestController.class)
                .should().resideInAnyPackage(ROOT + "..presentation..", ROOT + ".platform..")
                .check(productionClasses);
    }

    @Test
    void presentationDoesNotTouchPersistenceEntitiesOrRepositories() {
        noClasses().that().resideInAPackage(ROOT + "..presentation..")
                .should().dependOnClassesThat().areAnnotatedWith(Entity.class)
                .orShould().dependOnClassesThat().resideInAnyPackage(ROOT + "..infrastructure.persistence..",
                        "jakarta.persistence..", "org.springframework.data..")
                .orShould().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
                .check(productionClasses);
    }

    @Test
    void presentationNeverSeesCredentials() {
        noClasses().that().resideInAPackage(ROOT + "..presentation..")
                .should().dependOnClassesThat().areAssignableTo(PasswordCredential.class)
                .orShould().dependOnClassesThat().areAssignableTo(CredentialRepository.class)
                .orShould().dependOnClassesThat().areAssignableTo(PasswordHasher.class)
                .orShould().dependOnClassesThat().areAssignableTo(PasswordEncoder.class)
                .check(productionClasses);
    }

    @Test
    void controllersCannotAuthorizeWorkspacesThemselves() {
        noClasses().that().resideInAPackage(ROOT + "..presentation..")
                .should().dependOnClassesThat().areAssignableTo(WorkspaceAccessService.class)
                .check(productionClasses);
    }

    @Test
    void onlyTheWorkspaceApplicationLayerCreatesAnAuthorizedContext() {
        noClasses().that().resideOutsideOfPackage(ROOT + ".workspace.application")
                .should().callConstructorWhere(DescribedPredicate.describe("a constructor of WorkspaceAccess",
                        (JavaConstructorCall call) -> call.getTarget().getOwner().isEquivalentTo(WorkspaceAccess.class)))
                .check(productionClasses);
    }

    @Test
    void workspaceModuleDoesNotDependOnIdentity() {
        noClasses().that().resideInAPackage(ROOT + ".workspace..")
                .should().dependOnClassesThat().resideInAPackage(ROOT + ".identity..")
                .check(productionClasses);
    }
}
