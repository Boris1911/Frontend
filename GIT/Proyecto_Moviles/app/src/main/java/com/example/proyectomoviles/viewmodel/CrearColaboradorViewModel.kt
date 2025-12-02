package com.example.proyectomoviles.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectomoviles.model.Department
import com.example.proyectomoviles.model.Profile
import com.example.proyectomoviles.model.ProfileSkill
import com.example.proyectomoviles.model.Skill
import com.example.proyectomoviles.network.ApiService
import com.example.proyectomoviles.network.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class CrearColaboradorViewModel : ViewModel() {

    // --- Estados del Formulario ---
    private val _fullName = MutableStateFlow("")
    val fullName: StateFlow<String> = _fullName.asStateFlow()

    private val _position = MutableStateFlow("")
    val position: StateFlow<String> = _position.asStateFlow()
    
    private val _selectedRole = MutableStateFlow("collaborator")
    val selectedRole: StateFlow<String> = _selectedRole.asStateFlow()

    private val _selectedDepartment = MutableStateFlow<Department?>(null)
    val selectedDepartment: StateFlow<Department?> = _selectedDepartment.asStateFlow()

    // --- Listas de datos ---
    private val _departments = MutableStateFlow<List<Department>>(emptyList())
    val departments: StateFlow<List<Department>> = _departments.asStateFlow()

    private val _allSkills = MutableStateFlow<List<Skill>>(emptyList())
    val allSkills: StateFlow<List<Skill>> = _allSkills.asStateFlow()

    private val _selectedSkills = MutableStateFlow<List<SkillConGrado>>(emptyList())
    val selectedSkills: StateFlow<List<SkillConGrado>> = _selectedSkills.asStateFlow()

    // --- Estados de la UI ---
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _createSuccess = MutableStateFlow(false)
    val createSuccess: StateFlow<Boolean> = _createSuccess.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val api = RetrofitClient.instance.create(ApiService::class.java)
                _departments.value = api.getDepartments()
                _allSkills.value = api.getSkills()
            } catch (e: Exception) {
                _error.value = "Error al cargar datos: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    // --- Acciones del usuario ---
    fun onFullNameChange(newName: String) { _fullName.value = newName }
    fun onPositionChange(newPosition: String) { _position.value = newPosition }
    fun onRoleSelected(role: String) { _selectedRole.value = role }
    fun onDepartmentSelected(department: Department) { _selectedDepartment.value = department }

    fun addSkill(skill: Skill) {
        if (_selectedSkills.value.none { it.skill.id == skill.id }) {
            _selectedSkills.value += SkillConGrado(skill)
        }
    }

    fun removeSkill(skillId: Int) {
        _selectedSkills.value = _selectedSkills.value.filterNot { it.skill.id == skillId }
    }

    fun updateSkillGrade(skillId: Int, newGrade: Int) {
        _selectedSkills.value = _selectedSkills.value.map {
            if (it.skill.id == skillId) it.copy(grade = newGrade) else it
        }
    }

    fun crearColaborador() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _createSuccess.value = false

            try {
                val api = RetrofitClient.instance.create(ApiService::class.java)

                // 1. Preparamos la lista de Skills
                // Convertimos los datos de la UI (SkillConGrado) a datos de API (ProfileSkill)
                val skillsParaEnviar = _selectedSkills.value.map { skillUi ->
                    ProfileSkill(
                        // OJO: Enviamos un ID "falso" o vacío temporalmente.
                        // El Backend ignorará este valor y le pondrá el UUID correcto
                        // una vez que genere el perfil. Ponemos puros ceros para cumplir el formato UUID.
                        profileId = "00000000-0000-0000-0000-000000000000",
                        skillId = skillUi.skill.id,
                        grado = skillUi.grade
                    )
                }

                // 2. Preparamos el Perfil completo (Padre + Hijos)
                val profileToCreate = Profile(
                    id = null, // ¡IMPORTANTE! Enviamos null para que Supabase genere el UUID
                    fullName = _fullName.value,
                    position = _position.value,
                    departmentId = _selectedDepartment.value?.id,
                    role = _selectedRole.value,
                    isAvailableForChange = false, // O true, según tu lógica de negocio
                    profileSkills = skillsParaEnviar // <--- Aquí enviamos la lista anidada
                )

                // 3. Hacemos UNA SOLA llamada al servidor
                // El backend recibirá esto, creará el perfil, generará el UUID,
                // y luego guardará los skills automáticamente.
                api.createProfile(profileToCreate)

                _createSuccess.value = true

            } catch (e: Exception) {
                _error.value = "Error al crear el colaborador: ${e.localizedMessage}"
                e.printStackTrace()
            } finally {
                _isLoading.value = false
            }
        }
    }
}