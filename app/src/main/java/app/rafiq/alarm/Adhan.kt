package app.rafiq.alarm

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import app.rafiq.R

/** Quel enregistrement jouer. */
object Adhan {
    /**
     * L'adhan fourni avec l'application : Aaqib Azeez, déposé par Atcovi sur Wikimedia Commons, licence CC0.
     * Il n'a pas la phrase propre au Fajr, « as-salâtu khayrun mina n-nawm ».
     */
    fun included(c: Context): Uri = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${c.packageName}/${R.raw.adhan}")

    /** Le fichier de l'utilisateur d'abord, sinon celui de l'application. */
    fun uri(c: Context, chosen: String?): Uri = chosen?.let(Uri::parse) ?: included(c)
}
