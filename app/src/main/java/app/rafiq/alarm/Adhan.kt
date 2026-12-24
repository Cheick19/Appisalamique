package app.rafiq.alarm

import android.content.Context
import android.net.Uri
import app.rafiq.domain.Prayer

/** Quel enregistrement jouer. */
object Adhan {
    /** L'adhan fourni avec l'application ; null tant qu'aucun enregistrement libre de droits n'y est ajouté. */
    @Suppress("UNUSED_PARAMETER")
    fun included(c: Context, prayer: Prayer? = null): Uri? = null

    /** Le fichier de l'utilisateur d'abord, puis celui de l'application. */
    fun uri(c: Context, chosen: String?, prayer: Prayer?): Uri? = chosen?.let(Uri::parse) ?: included(c, prayer)
}
