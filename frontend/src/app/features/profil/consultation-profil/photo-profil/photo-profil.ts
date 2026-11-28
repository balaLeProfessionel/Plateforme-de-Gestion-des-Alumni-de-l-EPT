import { afterNextRender, Component, effect, ElementRef, inject, Injector, input, output, signal, viewChild } from '@angular/core';
import { firstValueFrom, Observable } from 'rxjs';

import { Profil } from '../../../../core/services/models/profil.model';
import { ProfilService } from '../../../../core/services/profil/profil-service';
import { AvatarMembre } from '../../../../shared/images/avatar-membre';
import { chargerImagePourRecadrage } from '../../../../shared/images/charger-image';
import { FORMAT_PHOTO_PROFIL } from '../../../../shared/images/recadrage';
import { RecadreurImage } from '../../../../shared/images/recadreur-image';

type Etape = 'recadrage' | 'apercu' | 'suppression' | 'erreur';

/**
 * Avatar de la carte de profil. Sur mon profil, un bouton posé dessus ouvre un menu (changer, supprimer) ;
 * la photo choisie est recadrée en carré de 600 px dans une fenêtre, montrée en aperçu, puis enregistrée.
 * L'ancienne photo est remplacée par le serveur.
 */
@Component({
  selector: 'app-photo-profil',
  imports: [AvatarMembre, RecadreurImage],
  templateUrl: './photo-profil.html',
  styleUrl: './photo-profil.scss',
  host: {
    '(document:click)': 'clicDocument($event)',
    '(keydown.escape)': 'fermerMenu(true)'
  }
})
export class PhotoProfil {
  private readonly profilService = inject(ProfilService);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly dialogue = viewChild<ElementRef<HTMLDialogElement>>('dialogue');
  private readonly champ = viewChild<ElementRef<HTMLInputElement>>('champ');

  readonly urlPhoto = input<string | null | undefined>(null);
  readonly prenom = input<string | null | undefined>(null);
  readonly nom = input<string | null | undefined>('');
  readonly roleMembre = input<string | null | undefined>(null);
  /** Mon profil : la photo peut être changée ou supprimée. */
  readonly modifiable = input(false);
  readonly modifiee = output<Profil>();

  protected readonly format = FORMAT_PHOTO_PROFIL;
  protected readonly menuOuvert = signal(false);
  protected readonly etape = signal<Etape | null>(null);
  protected readonly aRecadrer = signal<HTMLImageElement | null>(null);
  protected readonly fichier = signal<File | null>(null);
  protected readonly apercu = signal<string | null>(null);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');

  constructor() {
    effect(() => {
      const ouverte = this.etape() !== null;
      const dialogue = this.dialogue()?.nativeElement;
      if (!dialogue) return;
      if (ouverte && !dialogue.open) dialogue.showModal();
      else if (!ouverte && dialogue.open) dialogue.close();
    });
  }

  protected basculerMenu(): void {
    this.menuOuvert.update((ouvert) => !ouvert);
    if (this.menuOuvert()) this.focus('.menu button');
  }

  protected fermerMenu(rendreFocus = false): void {
    if (!this.menuOuvert()) return;
    this.menuOuvert.set(false);
    if (rendreFocus) this.focus('.bouton-photo');
  }

  protected clicDocument(evenement: Event): void {
    if (this.menuOuvert() && !this.hote.nativeElement.contains(evenement.target as Node)) this.fermerMenu();
  }

  protected choisirFichier(): void {
    this.fermerMenu();
    this.champ()?.nativeElement.click();
  }

  protected demanderSuppression(): void {
    this.fermerMenu();
    this.erreur.set(null);
    this.etape.set('suppression');
  }

  /** La photo choisie est vérifiée (type, poids, taille minimale) avant d'être recadrée. */
  protected async choisir(evenement: Event): Promise<void> {
    const champ = evenement.target as HTMLInputElement;
    const fichier = champ.files?.[0] ?? null;
    champ.value = '';
    if (!fichier) return;
    this.erreur.set(null);
    try {
      this.libererRecadrage();
      this.aRecadrer.set(await chargerImagePourRecadrage(fichier, FORMAT_PHOTO_PROFIL));
      this.etape.set('recadrage');
    } catch (erreur) {
      this.erreur.set(erreur instanceof Error ? erreur.message : 'Cette photo ne peut pas être utilisée.');
      this.etape.set('erreur');
    }
  }

  protected recadree(fichier: File): void {
    this.libererRecadrage();
    this.libererApercu();
    this.fichier.set(fichier);
    this.apercu.set(URL.createObjectURL(fichier));
    this.etape.set('apercu');
  }

  protected enregistrer(): Promise<void> {
    const fichier = this.fichier();
    if (!fichier) return Promise.resolve();
    return this.executer(this.profilService.modifierPhoto(fichier), 'Photo de profil mise à jour.',
      'La photo n’a pas pu être enregistrée. Réessayez.');
  }

  protected supprimer(): Promise<void> {
    return this.executer(this.profilService.supprimerPhoto(), 'Photo de profil supprimée.',
      'La photo n’a pas pu être supprimée. Réessayez.');
  }

  /** Fermeture par Échap, Annuler ou après l'enregistrement : tout est libéré, le focus revient au bouton. */
  protected fermer(): void {
    if (this.enCours()) return;
    this.etape.set(null);
    this.libererRecadrage();
    this.libererApercu();
    this.fichier.set(null);
    this.focus('.bouton-photo');
  }

  private async executer(requete: Observable<Profil>, succes: string, echec: string): Promise<void> {
    this.enCours.set(true);
    this.erreur.set(null);
    try {
      const profil = await firstValueFrom(requete);
      this.modifiee.emit(profil);
      this.enCours.set(false);
      this.annonce.set(succes);
      this.fermer();
    } catch (erreur) {
      const message = (erreur as { error?: { message?: string } })?.error?.message;
      this.erreur.set(message ?? echec);
      this.enCours.set(false);
    }
  }

  private libererRecadrage(): void {
    const image = this.aRecadrer();
    if (image) URL.revokeObjectURL(image.src);
    this.aRecadrer.set(null);
  }

  private libererApercu(): void {
    const url = this.apercu();
    if (url) URL.revokeObjectURL(url);
    this.apercu.set(null);
  }

  private focus(selecteur: string): void {
    afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>(selecteur)?.focus(),
      { injector: this.injector });
  }
}
