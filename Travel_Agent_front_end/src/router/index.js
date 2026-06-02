import { createRouter, createWebHistory } from 'vue-router';
import HomePage from '../pages/index.vue';
import LoginPage from '../pages/LoginPage.vue';
import RegisterPage from '../pages/RegisterPage.vue';
import ProfilePage from '../pages/ProfilePage.vue';
import PlanPage from '../pages/PlanPage.vue';
import EvaluationPage from '../pages/EvaluationPage.vue';
import DatasetManagementPage from '../pages/DatasetManagementPage.vue';

const routes = [
    {
        path: '/',
        name: 'index',
        component: HomePage
    },
    {
        path: '/login',
        name: 'login',
        component: LoginPage
    },
    {
        path: '/register',
        name: 'register',
        component: RegisterPage
    },
    {
        path: '/profile',
        name: 'profile',
        component: ProfilePage,
        meta: { requiresAuth: true }
    },
    {
        path: '/plan',
        name: 'plan',
        component: PlanPage
    },
    {
        path: '/evaluation',
        name: 'evaluation',
        component: EvaluationPage
    },
    {
        path: '/dataset',
        name: 'dataset',
        component: DatasetManagementPage,
        meta: { requiresAuth: true }
    }
];

const router = createRouter({
    history: createWebHistory(),
    routes
});

router.beforeEach((to, from, next) => {
    if (!to.meta.requiresAuth) {
        next();
        return;
    }

    const token = localStorage.getItem('token');
    if (!token) {
        next('/login');
        return;
    }

    next();
});

export default router;
