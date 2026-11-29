import { Component, inject, signal } from '@angular/core';
import { TYPES_ORGANISME } from '../../../core/data/types-organisme';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { OrganismeService } from '../../../core/services/organisme/organisme-service';
import { EquipeOrganismeService } from '../../../core/services/organisme/equipe-organisme';
import { FieldTree, form, FormField, required } from '@angular/forms/signals';
import { OrganismePublic } from '../../../core/services/models/organisme.model';
import { SectionGoogle } from '../../auth/section-google/section-google';

@Component({
  selector: 'app-completer-organisme',
  imports: [FormField, RouterLink, SectionGoogle],
  templateUrl: './completer-organisme.html',
  styleUrl: './completer-organisme.scss',
})
export class CompleterOrganisme {
  private readonly organismeService = inject(OrganismeService);
  private readonly equipeService = inject(EquipeOrganismeService);
  private readonly router = inject(Router);
  // Paramètres de l'organisme (route organisme/parametres) : la liaison Google y est proposée,
  // pas pendant la première complétion du profil.
  protected readonly enParametres = inject(ActivatedRoute).snapshot.data['parametres'] === true;

  protected readonly types = TYPES_ORGANISME;

  protected readonly modele = signal({
    description: '',
    secteurActivite: '',
    typeOrganisme: '',
    adresse: '',
    siteWeb: '',
    pays: ''
  });

  protected readonly formulaire = form(this.modele, (champ) => {
    required(champ.description, { message: "La description est obligatoire" });
    required(champ.secteurActivite, { message: "Le secteur d'activité est obligatoire" });
    required(champ.typeOrganisme, { message: "Le type d'organisme est obligatoire" });
  });

  protected readonly enChargement = signal(false);
  protected readonly chargementProfil = signal(true);
  // Vrai quand les champs obligatoires sont déjà enregistrés : on modifie un profil existant.
  // Le profil vide créé à l'inscription ne compte pas.
  protected readonly profilComplet = signal(false);
  protected readonly messageErreur = signal<string | null>(null);

  // Un recruteur voit le profil public de son organisme : seuls ses administrateurs le modifient (#215).
  protected readonly organismeRecruteur = signal<string | null>(null);

  constructor() {
    this.equipeService.rattachement().subscribe({
      next: (rattachement) => {
        if (rattachement.etat === 'DEMANDE_EN_ATTENTE') {
          void this.router.navigate(['/organisme/attente']);
        } else if (rattachement.role === 'RECRUTEUR') {
          this.organismeRecruteur.set(rattachement.organismeId);
          this.chargementProfil.set(false);
        } else {
          this.chargerProfil();
        }
      },
      error: () => this.chargerProfil(),
    });
  }

  protected chargerProfil(): void {
    this.chargementProfil.set(true);
    this.messageErreur.set(null);
    this.organismeService.obtenirMonProfil().subscribe({
      next: (profil) => {
        this.appliquerProfil(profil);
        this.chargementProfil.set(false);
      },
      error: (erreur) => {
        this.chargementProfil.set(false);
        this.messageErreur.set(erreur?.error?.message ?? 'Impossible de charger le profil de l’organisme.');
      }
    });
  }

  protected enErreur(champ: FieldTree<string>): boolean {
    return champ().touched() && champ().invalid();
  }

  valider(): void {
    if (this.formulaire().invalid()) {
      this.formulaire().markAsTouched();
      this.messageErreur.set('Merci de compléter les champs obligatoires ci-dessous.');
      return;
    }

    this.enChargement.set(true);
    this.messageErreur.set(null);

    this.organismeService.completerMonProfilOrganisme(this.modele()).subscribe({
      next: (profil) => {
        this.appliquerProfil(profil);
        this.enChargement.set(false);
        this.router.navigate(['/accueil']);
      },
      error: (err) => {
        this.enChargement.set(false);
        this.messageErreur.set(err?.error?.message ?? "Échec de l'enregistrement.");
      }
    });
  }

  passer(): void {
    // L'utilisateur peut différer la complétion, il pourra y revenir plus tard
    this.router.navigate(['/accueil']);
  }

  private appliquerProfil(profil: OrganismePublic): void {
    this.modele.set({
      description: profil.description ?? '',
      secteurActivite: profil.secteurActivite ?? '',
      typeOrganisme: profil.typeOrganisme ?? '',
      adresse: profil.adresse ?? '',
      siteWeb: profil.siteWeb ?? '',
      pays: profil.pays ?? ''
    });
    this.profilComplet.set(!!(profil.description && profil.secteurActivite && profil.typeOrganisme));
  }
}
