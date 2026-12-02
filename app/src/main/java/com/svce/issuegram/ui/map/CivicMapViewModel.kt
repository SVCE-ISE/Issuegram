package com.svce.issuegram.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.svce.issuegram.data.mapper.IssueMapper
import com.svce.issuegram.domain.usecase.issue.GetFeedIssuesUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class CivicMapViewModel(
    getFeedIssuesUseCase: GetFeedIssuesUseCase
) : ViewModel() {

    val issues = getFeedIssuesUseCase()
        .map { list ->
            list.mapIndexed { idx, issue ->
                IssueMapper.toCivicDto(
                    issue = issue,
                    id = idx.toLong() + 1L,
                    authorId = issue.reporterId.ifBlank { issue.authorId.orEmpty() }
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
}
