package dev.nenoeldeeb.education.absencerecord.presentation.screens.studentdetail

sealed interface StudentDetailScreenUiEffect {
    data object NavigateBack : StudentDetailScreenUiEffect
}