import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClusteringApi } from '../../core/api/clustering-api.service';
import { MockDb } from '../../core/mock/mock-db';
import { AlgorithmInfo, ClusteringJob, Criteria, SimulationResult } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { ScatterComponent } from '../../shared/charts';

@Component({
  selector: 'app-clustering-lab',
  imports: [FormsModule, DatePipe, DecimalPipe, ScatterComponent],
  template: `
    <div class="page">
      <div class="page-title">
        <div><h1>Laboratoire ML</h1><p>ML Clustering Engine · Python, FastAPI, scikit-learn · base MongoDB</p></div>
      </div>

      <div class="grid g-3">
        @for (a of algorithms(); track a.code) {
          <div class="card" [class.yellow]="a.code === 'KMEANS_STRATIFIED'">
            <h3>{{ a.name }}</h3>
            <p class="small muted mt-s">{{ a.description }}</p>
            <span class="chip mt-s mono">{{ a.code }}</span>
          </div>
        }
      </div>

      <div class="grid g-3">
        <div class="card">
          <div class="card-head"><h3><span class="mi">history</span> Jobs de clustering</h3></div>
          <div class="col">
            @for (j of jobs(); track j.id) {
              <button class="job" [class.active]="selected()?.id === j.id" (click)="selected.set(j)">
                <span class="mono bold">{{ j.id }}</span>
                <span class="small muted">{{ j.algorithm }} · k = {{ j.k }} · {{ j.points.length }} profils</span>
                <span class="small">{{ j.startedAt | date:'dd/MM HH:mm' }} · <b [style.color]="j.status === 'DONE' ? 'var(--green)' : 'inherit'">{{ j.status }}</b></span>
              </button>
            } @empty { <p class="empty">Aucun job.</p> }
          </div>
        </div>
        <div class="card span-2">
          @if (selected(); as j) {
            <div class="card-head"><h3><span class="mi">scatter_plot</span> Projection ACP 2D · {{ j.id }}</h3><span class="card-sub">GET /api/clustering/jobs/:id/projection</span></div>
            <app-scatter [points]="points()" />
            <div class="row wrap mt-s">
              @for (c of j.clusters; track c.clusterId) { <span class="chip"><span class="sw" [style.background]="c.color"></span> {{ c.label }} · {{ c.size }}</span> }
            </div>
            <div class="grid g-4 mt">
              <div><div class="stat-value">{{ j.metrics.gpaStdDev | number:'1.2-2' }}</div><div class="stat-label">Écart-type GPA</div></div>
              <div><div class="stat-value">{{ j.metrics.skillCoverage }} %</div><div class="stat-label">Couverture</div></div>
              <div><div class="stat-value">{{ j.metrics.diversityIndex | number:'1.2-2' }}</div><div class="stat-label">Diversité</div></div>
              <div><div class="stat-value">{{ j.metrics.silhouette | number:'1.2-2' }}</div><div class="stat-label">Silhouette</div></div>
            </div>
          } @else { <div class="empty">Sélectionnez un job.</div> }
        </div>
      </div>

      <div class="card">
        <div class="card-head"><h3><span class="mi">compare_arrows</span> Comparer à une répartition aléatoire</h3><span class="card-sub">POST /api/clustering/simulate</span></div>
        <div class="row wrap">
          <div class="field" style="width:160px"><label>Taille des groupes</label><input class="input" type="number" min="2" max="8" [(ngModel)]="size" /></div>
          <div class="field" style="width:160px"><label>Poids GPA</label><input class="input" type="number" min="0" max="100" [(ngModel)]="weights.gpa" /></div>
          <div class="field" style="width:160px"><label>Poids compétences</label><input class="input" type="number" min="0" max="100" [(ngModel)]="weights.skills" /></div>
          <button class="btn primary" style="align-self:flex-end" [disabled]="simulating()" (click)="simulate()"><span class="mi">science</span> {{ simulating() ? 'Simulation…' : 'Simuler' }}</button>
        </div>
        @if (sim(); as s) {
          <div class="compare mt pop">
            @for (m of metricsRows; track m.key) {
              <div class="cmp-row">
                <span class="bold">{{ m.label }}</span>
                <div class="cmp-bars">
                  <div class="row small"><span style="width:90px">Optimisé</span><div class="bar grow green"><span [style.width.%]="m.scale(s.optimized[m.key])"></span></div><b style="width:60px;text-align:right">{{ s.optimized[m.key] | number:'1.0-2' }}</b></div>
                  <div class="row small"><span style="width:90px">Aléatoire</span><div class="bar grow"><span [style.width.%]="m.scale(s.random[m.key])" style="background:#b7b1a5"></span></div><b style="width:60px;text-align:right">{{ s.random[m.key] | number:'1.0-2' }}</b></div>
                </div>
                <span class="small muted">{{ m.better }}</span>
              </div>
            }
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .job{display:flex;flex-direction:column;gap:2px;text-align:left;padding:10px 12px;border:1.6px solid #1e1e1e;border-radius:14px;background:#fff;cursor:pointer;font-family:inherit}
    .job:hover,.job.active{background:#fff3cf}
    .sw{width:10px;height:10px;border-radius:50%;display:inline-block;border:1px solid #1e1e1e}
    .compare{display:flex;flex-direction:column;gap:14px}
    .cmp-row{display:grid;grid-template-columns:200px 1fr 160px;gap:16px;align-items:center}
    .cmp-bars{display:flex;flex-direction:column;gap:6px}
  `],
})
export class ClusteringLabPage {
  private api = inject(ClusteringApi);
  private toast = inject(ToastService);
  private db = inject(MockDb);
  algorithms = signal<AlgorithmInfo[]>([]);
  jobs = signal<ClusteringJob[]>([]);
  selected = signal<ClusteringJob | null>(null);
  sim = signal<SimulationResult | null>(null);
  simulating = signal(false);
  size = 4;
  weights: Criteria = { gpa: 40, skills: 30, styles: 15, interests: 15 };
  metricsRows: { key: 'gpaStdDev' | 'skillCoverage' | 'diversityIndex'; label: string; better: string; scale: (v: number) => number }[] = [
    { key: 'gpaStdDev', label: 'Écart-type des moyennes', better: 'plus bas = plus équitable', scale: (v) => Math.min(100, v * 60) },
    { key: 'skillCoverage', label: 'Couverture des compétences', better: 'plus haut = mieux', scale: (v) => v },
    { key: 'diversityIndex', label: 'Diversité des profils', better: 'plus haut = mieux', scale: (v) => v * 100 },
  ];
  points = computed(() => {
    const j = this.selected();
    return j ? j.points.map((p) => ({ x: p.x, y: p.y, color: j.clusters[p.clusterId].color, label: this.db.name(p.studentId) })) : [];
  });

  constructor() {
    this.api.algorithms().subscribe((a) => this.algorithms.set(a));
    this.api.jobs().subscribe((j) => { this.jobs.set(j); this.selected.set(j[0] ?? null); });
  }

  simulate() {
    this.simulating.set(true);
    this.api.simulate(1, +this.size, { ...this.weights, gpa: +this.weights.gpa, skills: +this.weights.skills }).subscribe({
      next: (s) => { this.sim.set(s); this.simulating.set(false); },
      error: (e) => { this.simulating.set(false); this.toast.fromError(e); },
    });
  }
}
