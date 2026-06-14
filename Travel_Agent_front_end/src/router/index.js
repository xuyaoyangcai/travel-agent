import { createRouter, createWebHistory } from 'vue-router';
import HomePage from '../pages/index.vue';
import LoginPage from '../pages/LoginPage.vue';
import RegisterPage from '../pages/RegisterPage.vue';
import ProfilePage from '../pages/ProfilePage.vue';
import PlanPage from '../pages/PlanPage.vue';
import EvaluationPage from '../pages/EvaluationPage.vue';
import DatasetManagementPage from '../pages/DatasetManagementPage.vue';
import ConversationPage from '../pages/ConversationPage.vue';
import ToolConfigPage from '../pages/ToolConfigPage.vue';
import SkillPage from '../pages/SkillPage.vue';
import KnowledgePage from '../pages/KnowledgePage.vue';
import DataSourcePage from '../pages/DataSourcePage.vue';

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
    },
    {
        path: '/conversations',
        name: 'conversations',
        component: ConversationPage,
        meta: { requiresAuth: true }
    },
    {
        path: '/tools',
        name: 'tools',
        component: ToolConfigPage,
        meta: { requiresAuth: true }
    },
    {
        path: '/skills',
        name: 'skills',
        component: SkillPage,
        meta: { requiresAuth: true }
    },
    {
        path: '/knowledge',
        name: 'knowledge',
        component: KnowledgePage,
        meta: { requiresAuth: true }
    },
    {
        path: '/datasources',
        name: 'datasources',
        component: DataSourcePage,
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
