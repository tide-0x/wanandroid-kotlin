package com.study.wanandroid.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.study.wanandroid.ui.home.BannerState
import com.study.wanandroid.common.customTab
import com.study.wanandroid.data.remote.dto.BannerImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

//轮播图（无状态组件：状态与重试回调由调用方传入）
@Composable
fun Banner(
    state: BannerState,
    onRetry: () -> Unit
) {
    when (state) {
        is BannerState.Loading -> {

        }

        is BannerState.Success -> {
            if (state.banner.isNotEmpty()) {
                BannerHorizontalPager(images = state.banner)
            }
        }

        is BannerState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onRetry() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "加载失败，点击重试",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun BannerHorizontalPager(images: List<BannerImage>, autoScrollDuration: Long = 3000L) {
    val actualCount = images.size
    if (actualCount == 0) return

    //无限轮播核心：一个极大的虚拟页数
    val virtualCount = Int.MAX_VALUE
    //初始页面设置在中间，且取模后正好对应真实的第 0 张图
    val initialPage = virtualCount / 2 - (virtualCount / 2) % actualCount
    val pagerState = rememberPagerState(initialPage = initialPage) { virtualCount }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isResumed by lifecycleOwner.lifecycle.currentStateAsState()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        HorizontalPager(
            modifier = Modifier.fillMaxSize(),
            state = pagerState,
            //contentPadding = PaddingValues(horizontal = 10.dp),
            //pageSpacing = 16.dp
        ) { page ->
            val realIndex = page % actualCount
            BannerCard(
                bannerImage = images[realIndex],
                modifier = Modifier.fillMaxSize()
            )
        }
        DotIndicators(
            pageCount = actualCount,
            currentPage = pagerState.currentPage % actualCount,
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }

    //修复：页面被频繁切换/销毁时，PagerState 可能残留"半页偏移"（同时露出两张图），
    //且该分数偏移会被 rememberSaveable 保存并恢复。进入时若发现偏移不为 0，先对齐回整页。
    LaunchedEffect(Unit) {
        if (pagerState.currentPageOffsetFraction != 0f) {
            pagerState.scrollToPage(pagerState.currentPage)
        }
    }

    //自动轮播：只在前后台切换时重启，不再绑 isDragged
    //（绑 isDragged 会在手指按下/抬起的瞬间取消正在进行的翻页动画，动画中断就停在两张图中间）
    LaunchedEffect(isResumed) {
        if (isResumed != Lifecycle.State.RESUMED) return@LaunchedEffect
        while (true) {
            delay(timeMillis = autoScrollDuration)
            //用户正在拖动或惯性滑动时跳过这一轮，避免程序动画和手势抢滚动
            if (!pagerState.isScrollInProgress) {
                try {
                    //virtualCount足够大，可以直接+1
                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                } catch (e: CancellationException) {
                    //被取消（切页面、退到后台）时把位置归位，防止长期停在半页状态
                    withContext(NonCancellable) {
                        pagerState.scrollToPage(pagerState.currentPage)
                    }
                    throw e
                }
            }
        }
    }

}

@Composable
fun BannerCard(bannerImage: BannerImage, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = {
                customTab(context = context, url = bannerImage.url)
            })
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)//ImageRequest 本身
                .data(bannerImage.imagePath)
                .crossfade(true)//在请求成功完成时启用淡入淡出动画
                .build(),
            contentDescription = bannerImage.desc,
            contentScale = ContentScale.Crop,//Crop 保持比例并填满容器
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun DotIndicators(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { iteration ->
            val color = if (currentPage == iteration) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)

            Canvas(
                modifier = Modifier
                    .size(12.dp)
                    .padding(horizontal = 2.dp),
                onDraw = {
                    drawCircle(color = color)
                }
            )
        }
    }
}