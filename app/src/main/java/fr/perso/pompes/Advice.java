package fr.perso.pompes;

/** Temps conseillé par jour, en minutes (0 = laisser libre). Un réglage moyen, ni trop strict ni trop large. */
public final class Advice {
    // Catégories Android : jeu = 0, vidéo = 2, réseau social = 4.
    public static int minutes(String app, int category) {
        switch (app) {
            // Messages : on ne coupe pas le contact avec les gens.
            case "com.whatsapp": case "com.facebook.orca": case "org.telegram.messenger":
            case "com.google.android.apps.messaging": case "com.android.mms": case "org.thoughtcrime.securesms": return 0;
            case "com.google.android.youtube": case "com.netflix.mediaclient": case "com.amazon.avod.thirdpartyclient":
            case "com.disney.disneyplus": return 60;
            case "com.zhiliaoapp.musically": case "com.ss.android.ugc.trill": case "tv.twitch.android.app": return 45;
            case "com.snapchat.android": return 40;
            case "com.instagram.android": case "com.facebook.katana": case "com.twitter.android": case "com.reddit.frontpage":
            case "com.pinterest": case "com.ebay.mobile": case "fr.vinted": case "fr.leboncoin": return 30;
            case "com.einnovation.temu": case "com.zzkko": return 20;
            default: return category == 0 ? 30 : category == 4 ? 30 : category == 2 ? 60 : 0;
        }
    }
}
