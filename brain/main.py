# LENGE SMART AI
# Premier moteur de commandes locales

def assistant():
    print("\n================================")
    print("       LENGE SMART AI")
    print("================================")
    print("Assistant local démarré.")
    print("Écris 'aide' pour voir les commandes.")
    print("Écris 'quitter' pour arrêter.\n")

    while True:
        commande = input("TOI > ").strip().lower()

        if commande == "quitter":
            print("LENGE SMART AI > À bientôt !")
            break

        elif commande == "aide":
            print("Commandes disponibles :")
            print("- bonjour")
            print("- heure")
            print("- quitter")

        elif commande == "bonjour":
            print("LENGE SMART AI > Bonjour ! Je suis ton assistant.")

        elif commande == "heure":
            from datetime import datetime
            print("LENGE SMART AI >", datetime.now().strftime("%H:%M"))

        else:
            print("LENGE SMART AI > Je ne connais pas encore cette commande.")

if __name__ == "__main__":
    assistant()
