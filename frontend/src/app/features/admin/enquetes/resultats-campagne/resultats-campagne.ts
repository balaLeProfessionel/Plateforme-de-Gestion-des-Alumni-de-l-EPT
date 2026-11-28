import { DatePipe, DecimalPipe, DOCUMENT } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { CampagnesService } from '../../../../core/services/enquetes/campagnes';
import { enregistrerFichier } from '../../../../shared/telecharger';
import { LIBELLES_TYPE_QUESTION, ResultatQuestion, ResultatsCampagne } from '../../../../core/services/models/enquete.model';

/**
 * Résultats d’une campagne ouverte, clôturée ou archivée (#55) : taux de réponse, répartition des choix et des notes
 * en barres, moyenne des nombres, textes libres (sans auteur), export CSV.
 */
@Component({
  selector: 'app-resultats-campagne',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './resultats-campagne.html',
  styleUrls: ['../../formulaire-admin.scss', '../../etats-admin.scss', '../enquetes-admin.scss', './resultats-campagne.scss'],
})
export class ResultatsCampagneComponent {
  private readonly service = inject(CampagnesService);
  private readonly document = inject(DOCUMENT);
  readonly campagneId = input.required<string>();

  protected readonly resultats = signal<ResultatsCampagne | null>(null);
  protected readonly erreur = signal(false);
  protected readonly exportEnCours = signal(false);
  protected readonly erreurExport = signal(false);
  protected readonly libellesType = LIBELLES_TYPE_QUESTION;

  constructor() {
    effect(() => this.charger(this.campagneId()));
  }

  protected charger(id: string): void {
    this.erreur.set(false);
    this.service.resultats(id).subscribe({
      next: (resultats) => this.resultats.set(resultats),
      error: () => this.erreur.set(true),
    });
  }

  /** Part d’une répartition, en pourcentage des réponses à la question. */
  protected part(nombre: number, question: ResultatQuestion): number {
    return question.nombreReponses === 0 ? 0 : Math.round((nombre * 100) / question.nombreReponses);
  }

  /** Plus grand effectif d’une répartition : la réponse en tête est mise en avant. */
  protected maximum(question: ResultatQuestion): number {
    return Math.max(0, ...question.repartition.map((ligne) => ligne.nombre));
  }

  /** Hauteur d’une colonne de l’échelle, relative à la note la plus donnée. */
  protected hauteur(nombre: number, question: ResultatQuestion): number {
    const max = this.maximum(question);
    return max === 0 ? 0 : Math.round((nombre * 100) / max);
  }

  protected exporter(): void {
    this.exportEnCours.set(true);
    this.erreurExport.set(false);
    this.service.exporter(this.campagneId()).subscribe({
      next: (fichier) => {
        enregistrerFichier(this.document, fichier, `enquete-${this.campagneId()}.csv`);
        this.exportEnCours.set(false);
      },
      error: () => {
        this.exportEnCours.set(false);
        this.erreurExport.set(true);
      },
    });
  }
}
