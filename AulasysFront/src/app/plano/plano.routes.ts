import { Routes } from '@angular/router';
import PlanoView from './features/plano-view/plano-view';

const planoRoutes: Routes = [
  {
    path: '',
    title: 'Plano · AulaSys',
    component: PlanoView,
  },
];

export default planoRoutes;
