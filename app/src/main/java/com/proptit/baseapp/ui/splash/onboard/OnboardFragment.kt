package com.proptit.baseapp.ui.splash.onboard

import androidx.databinding.ViewDataBinding
import androidx.viewpager2.widget.ViewPager2
import com.proptit.baseapp.ultis.orZero
import com.proptit.baseapp.R
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.common.adapter.BaseViewPagerAdapter

import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM
import com.proptit.baseapp.databinding.FragmentOnboardBinding
import com.proptit.baseapp.ultis.safeNavigate
import com.proptit.baseapp.ultis.setOnSingleClickListener
import timber.log.Timber
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class OnboardFragment : BaseFragmentNotRequireVM<FragmentOnboardBinding>() {

    @Inject
    lateinit var basePrefers: BasePrefers

    override val layoutId: Int
        get() = R.layout.fragment_onboard

    private var previousPosition = 0
    private var scrollingViewPager: Boolean = false
    private var adapter: BaseViewPagerAdapter? = null

    override fun setupUI() {
        super.setupUI()
        val fragmentList: ArrayList<BaseFragmentNotRequireVM<out ViewDataBinding>> = arrayListOf(
            OnboardChildFragment.newInstance(
                0,
                R.drawable.ob1,
                R.string.ob1_title,
                R.string.ob1_description
            ),
            OnboardChildFragment.newInstance(
                1,
                R.drawable.ob2,
                R.string.ob2_title,
                R.string.ob2_description
            ),
            OnboardChildFragment.newInstance(
                2,
                R.drawable.ob3,
                R.string.ob3_title,
                R.string.ob3_description
            ),
            OnboardChildFragment.newInstance(
                3,
                R.drawable.ob4,
                R.string.ob4_title,
                R.string.ob4_description
            ),
        )
        adapter = BaseViewPagerAdapter(childFragmentManager, lifecycle)
        adapter?.init(fragmentList)
        binding?.viewpagerOnboard?.adapter = adapter
        binding?.viewpagerOnboard?.registerOnPageChangeCallback(object :
            ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                if (position == fragmentList.size - 1) {
                    binding?.continueButton?.setText(R.string.get_started_btn)
                } else {
                    binding?.continueButton?.setText(R.string.next)
                }
            }

            override fun onPageScrollStateChanged(state: Int) {
                super.onPageScrollStateChanged(state)
                when (state) {
                    ViewPager2.SCROLL_STATE_DRAGGING -> scrollingViewPager = true
                    ViewPager2.SCROLL_STATE_IDLE -> {
                        if (scrollingViewPager) {
                            val prevOB = "Ob${previousPosition + 1}"
                            val currentOB = "Ob${binding?.viewpagerOnboard?.currentItem?.plus(1)}"
                            Timber.d("Onboard Swipe $prevOB -> $currentOB")
                        }
                        previousPosition = binding?.viewpagerOnboard?.currentItem.orZero()
                        scrollingViewPager = false
                    }

                    ViewPager2.SCROLL_STATE_SETTLING -> {}
                }
            }
        })
        binding?.apply { indicatorView.attachTo(viewpagerOnboard) }
    }

    override fun onStart() {
        super.onStart()
        if (basePrefers.restart_onboarding) {
            binding?.apply {
                viewpagerOnboard.setCurrentItem(0, false)
                indicatorView.attachTo(viewpagerOnboard)
            }
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            continueButton.setOnSingleClickListener {
                if (viewpagerOnboard.currentItem < ((adapter?.itemCount?.minus(1)) ?: 0)) {
                    viewpagerOnboard.currentItem += 1
                } else {
                    gotoWelcome()
                }
            }
        }
    }

    private fun gotoWelcome() {
        basePrefers.doneOnboard = true
        safeNavigate(OnboardFragmentDirections.actionOnboardFragmentToWelcomeFragment())
    }
}
