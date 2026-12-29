import org.junit.Test

/** Runs the rule tests in CoreTest.kt together with the rest. They also run on their own, without Android, with run-core-tests.sh. */
class RulesTest { @Test fun rules() = main(arrayOf("src/main/assets/masajid/icc-tempe.csv")) }
