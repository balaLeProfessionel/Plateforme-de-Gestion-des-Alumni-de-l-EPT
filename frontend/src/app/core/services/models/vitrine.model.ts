/** Ce qu'une personne sans compte voit d'un événement officiel. */
export interface EvenementPublic {
  titre: string;
  lieu: string | null;
  dateDebut: string;
  urlImage: string | null;
}
