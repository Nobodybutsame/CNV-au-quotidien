package fr.cnvquotidien.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjetTest {
    @Test
    fun lePackageEstCelAttendu() {
        assertEquals("fr.cnvquotidien.app", CnvApplication::class.java.`package`?.name)
    }
}
