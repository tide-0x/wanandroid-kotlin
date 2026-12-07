package com.study.wanandroid.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.study.wanandroid.R
import com.study.wanandroid.ui.AuthViewModel
import com.study.wanandroid.ui.collect.CollectScreen
import com.study.wanandroid.ui.collect.CollectViewModel
import com.study.wanandroid.ui.component.ContentBottomBar
import com.study.wanandroid.ui.home.HomeScreen
import com.study.wanandroid.ui.home.HomeViewModel
import com.study.wanandroid.ui.login.LoginScreen
import com.study.wanandroid.ui.mine.MineScreen
import com.study.wanandroid.ui.search.SearchScreen
import com.study.wanandroid.ui.search.SearchViewModel


enum class WanAndroidRoute(@StringRes val title: Int) {
    Login(title = R.string.login),
    Home(title = R.string.home),
    Collect(title = R.string.collect),
    Mine(title = R.string.mine),
    Search(title = R.string.search)
}

@Composable
fun MainNav() {
    //在导航层统一创建各 ViewModel（此处作用域是 Activity，配置变更/页面切换时状态不丢）
    val authViewModel: AuthViewModel = viewModel()
    val homeViewModel: HomeViewModel = viewModel()
    val searchViewModel: SearchViewModel = viewModel()
    val collectViewModel: CollectViewModel = viewModel()

    val isLoggedIn by authViewModel.isLogged.collectAsState()

    val navController: NavHostController = rememberNavController()

    //使用 LaunchedEffect 监听登录状态变化，并伴随清空返回栈
    LaunchedEffect(isLoggedIn) {
        val targetRoute = if (isLoggedIn) WanAndroidRoute.Home.name else WanAndroidRoute.Login.name
        val currentRoute = navController.currentDestination?.route

        // 只有当前页面与目标页面不一致时才跳转，防止冷启动时多触发一次跳转
        if (currentRoute != null && currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                // 清空整个返回栈
                popUpTo(0) { inclusive = true }
            }
        }
    }

    //获取当前返回栈的栈顶条目，用它的 destination.route 判断当前页面
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    //底部栏只在三个主 Tab 页显示（搜索、登录页不显示）
    //注意：currentRoute 只在 NavHost 外层使用，绝不可传进 composable{} ——
    //NavHost 的 builder 会被 remember，一旦捕获了会变化的值，每次导航都会重建导航图、
    //清空返回栈与 saveState 保存的状态，表现为"点一次不跳转"。
    val showBottomBar = currentRoute == WanAndroidRoute.Home.name ||
            currentRoute == WanAndroidRoute.Collect.name ||
            currentRoute == WanAndroidRoute.Mine.name

    //用 remember 固定引用，保证传入 NavHost 的回调实例稳定
    val navigateToBottomTab: (String) -> Unit = remember(navController) {
        { route ->
            //已在目标页则不再入栈，避免重复条目
            if (navController.currentDestination?.route != route) {
                navController.navigate(route) {
                    //统一弹回起始页（Home），保留各 Tab 自己的状态
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                ContentBottomBar(
                    currentRoute = currentRoute,
                    onClick = navigateToBottomTab
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                //底部栏已由外层 Scaffold 处理，避免内层 Scaffold 重复加导航栏高度
                .consumeWindowInsets(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            navController = navController,
            //初始占位，实际startDestination由LaunchedEffect块决定
            startDestination = if (isLoggedIn) WanAndroidRoute.Home.name else WanAndroidRoute.Login.name,
            enterTransition = { fadeIn(animationSpec = tween(300)) },
            exitTransition = { fadeOut(animationSpec = tween(300)) }
        ) {
            //登录注册
            composable(route = WanAndroidRoute.Login.name) {
                LoginScreen(viewModel = authViewModel)
            }

            //主页
            composable(route = WanAndroidRoute.Home.name) {
                HomeScreen(
                    viewModel = homeViewModel,
                    searchOnClick = {
                        navController.navigate(WanAndroidRoute.Search.name)
                    }
                )
            }

            //收藏
            composable(route = WanAndroidRoute.Collect.name) {
                CollectScreen(viewModel = collectViewModel)
            }

            //我的
            composable(route = WanAndroidRoute.Mine.name) {
                MineScreen(viewModel = authViewModel)
            }

            //搜索
            composable(route = WanAndroidRoute.Search.name) {
                SearchScreen(
                    viewModel = searchViewModel,
                    backToHomeScreen = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}
